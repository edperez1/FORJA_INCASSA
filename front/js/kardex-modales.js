/* ============================================================================
 *  INCASA · js/kardex-modales.js
 *  ---------------------------------------------------------------------------
 *  Diálogos del KARDEX que se abren desde varias vistas:
 *
 *    registrarMovimiento(prellenado)  alta de I, E, S, D, T, DES, TR
 *    verCertificado(numero | id)      trazabilidad de una bobina: su ruta
 *    registrarCertificado()           alta de un certificado sin movimiento
 *    verMovimiento(m)                 ficha, corrección y anulación
 *
 *  El formulario de movimiento se adapta al tipo: sugiere la bodega correcta,
 *  filtra orígenes y destinos válidos y, en una salida con certificado, toma
 *  producto y peso de la bobina sin pedir un pesaje nuevo.
 *  ==========================================================================*/

import { API } from './api.js';
import { Estado } from './estado.js';
import { $, $$, esc, aviso, abrirModal, hoyISO, marcarCampos, puede, fechaHora } from './ui.js';
import {
  catalogoKardex, centro, producto, nombreCentro, nombreProducto, centrosDe, opcionesCentros,
  campoProducto, enlazarProducto, leerProducto, kg, fechaCorta, TIPOS, etiquetaTipo, etiquetaEstadoCert,
  cabezaModal, pieModal, conCarga, valor, tabla, pedirTexto
} from './kardex-comun.js';

/** Qué centros admite cada tipo y cuáles se proponen (mismas reglas que el servidor). */
const REGLAS = {
  I:   { origen: [], destino: ['BODEGA'], destinoPorDefecto: 'SEM', cert: 'opcional',
         ayuda: 'Existencia de arranque de una bodega (carga inicial o bobinas de otro sistema).' },
  E:   { origen: ['PLANTA', 'ORIGEN'], destino: ['BODEGA'], destinoPorDefecto: 'SEM', cert: 'nace',
         ayuda: 'Lo que una planta produjo y entrega a la bodega. Aquí se registra el certificado de la bobina.' },
  S:   { origen: ['BODEGA'], origenPorDefecto: 'SEM', destino: ['PLANTA', 'CONSUMO', 'DESTINO', 'BODEGA'], cert: 'usa',
         ayuda: 'La bodega entrega una bobina a una planta o destino. Con certificado no hace falta volver a pesar.' },
  D:   { origen: ['PLANTA'], destino: ['BODEGA'], destinoPorDefecto: 'SEM', cert: 'devuelve',
         ayuda: 'Una planta devuelve material a la bodega.' },
  T:   { origen: ['PLANTA'], destino: ['BODEGA'], destinoPorDefecto: 'PT', cert: 'no',
         ayuda: 'Producción terminada informada por la planta (sin certificado).' },
  DES: { origen: ['PLANTA'], destino: ['BODEGA'], destinoPorDefecto: 'DES', cert: 'no',
         ayuda: 'Desperdicio pesado en la planta: óxido, amarras, recortes…' },
  TR:  { origen: ['BODEGA', 'PLANTA', 'ORIGEN', 'CONSUMO', 'DESTINO'], destino: ['BODEGA', 'PLANTA', 'ORIGEN', 'CONSUMO', 'DESTINO'], cert: 'usa',
         ayuda: 'Movimiento entre dos centros que no es producción, salida ni devolución.' }
};

const porAbrev = a => centrosDe().find(c => c.abreviatura === a)?.id || '';

/* ============================================================================
 *  REGISTRAR MOVIMIENTO
 * ==========================================================================*/

/**
 * @param {object} [pre] { tipo, productoId, origenId, destinoId, certificado, produccionId, pesajeId, pesoKg }
 * @returns {Promise<object|null>} el movimiento guardado
 */
export async function registrarMovimiento(pre = {}) {
  await catalogoKardex();
  const tipoInicial = pre.tipo || 'E';
  const maquinas = (await catalogoKardex()).maquinas.filter(m => m.activa);
  const unidades = (await catalogoKardex()).unidades.filter(u => u.activo);
  let pesajes = [];
  try {
    ({ datos: pesajes } = await API.listarPesajes({ desde: hoyISO(-2), hasta: hoyISO(), porPagina: 60 }));
  } catch { /* el vínculo con pesaje es opcional */ }

  return new Promise(resolver => {
    let guardado = null;
    abrirModal({
      ancho: 'ancho',
      alCerrar: () => resolver(guardado),
      html: `
        ${cabezaModal({ sello: 'ok', icono: 'clipboard-list', titulo: 'Registrar movimiento',
                        texto: 'Libro de movimientos del KARDEX' })}
        <form novalidate>
          <div class="modal__cuerpo kx-modal">
            <fieldset class="kx-tipos" aria-label="Tipo de movimiento">
              ${Object.entries(REGLAS).map(([t]) => `
                <label>
                  <input type="radio" name="kx-tipo" value="${t}" ${t === tipoInicial ? 'checked' : ''}>
                  ${etiquetaTipo(t)}
                  <span><b>${esc(TIPOS[t].nombre)}</b></span>
                </label>`).join('')}
            </fieldset>
            <p class="nota" id="kx-ayuda" style="margin-top:12px"><i data-icono="info"></i><span></span></p>

            <div class="rejilla rejilla--3" style="margin-top:14px">
              <div class="campo">
                <label for="kx-fecha">Fecha <span class="obligatorio">*</span></label>
                <input id="kx-fecha" type="date" required value="${esc(pre.fecha || hoyISO())}" max="${hoyISO(1)}">
              </div>
              <div class="campo">
                <label for="kx-origen">Origen</label>
                <select id="kx-origen"></select>
              </div>
              <div class="campo">
                <label for="kx-destino">Destino</label>
                <select id="kx-destino"></select>
              </div>
            </div>

            <div class="kx-ruta" id="kx-ruta" aria-live="polite" style="margin-top:6px"></div>

            <div class="rejilla rejilla--2" id="kx-bloque-cert">
              <div class="campo">
                <label for="kx-certificado">Número de certificado <small id="kx-cert-rotulo"></small></label>
                <div class="campo__control">
                  <i data-icono="file-check"></i>
                  <input id="kx-certificado" type="text" maxlength="20" spellcheck="false" inputmode="numeric"
                         placeholder="p. ej. 290733" value="${esc(pre.certificado || '')}">
                </div>
              </div>
              <div class="kx-cert" id="kx-cert-estado" hidden></div>
            </div>

            <div class="rejilla rejilla--1">
              ${campoProducto({ id: 'kx-producto', elegido: pre.productoId })}
            </div>

            <div class="rejilla rejilla--3">
              <div class="campo">
                <label for="kx-peso">Peso neto (kg) <span class="obligatorio" id="kx-peso-ob">*</span></label>
                <input id="kx-peso" type="number" min="0.01" step="0.01" inputmode="decimal" value="${esc(pre.pesoKg ?? '')}">
                <small id="kx-peso-ayuda"></small>
              </div>
              <div class="campo">
                <label for="kx-turno">Turno</label>
                <select id="kx-turno">
                  <option value="">—</option><option value="A">Turno A</option><option value="B">Turno B</option>
                </select>
              </div>
              <div class="campo">
                <label for="kx-maquina">Máquina</label>
                <select id="kx-maquina"><option value="">—</option></select>
              </div>
              <div class="campo">
                <label for="kx-cantidad">Cantidad <small>(opcional)</small></label>
                <input id="kx-cantidad" type="number" min="0" step="0.01" inputmode="decimal">
              </div>
              <div class="campo">
                <label for="kx-unidad">Unidad</label>
                <select id="kx-unidad">
                  <option value="">—</option>
                  ${unidades.map(u => `<option value="${u.id}" data-factor="${u.factorKg ?? ''}">${esc(u.nombre)} (${esc(u.codigo)})</option>`).join('')}
                </select>
                <small id="kx-cantidad-ayuda"></small>
              </div>
              <div class="campo">
                <label for="kx-pesaje">Pesaje que lo respalda <small>(opcional)</small></label>
                <select id="kx-pesaje">
                  <option value="">Sin pesaje del sistema</option>
                  ${pesajes.map(p => `<option value="${p.id}" data-neto="${p.pesoNeto}" ${String(p.id) === String(pre.pesajeId) ? 'selected' : ''}>
                      ${esc(p.folio)} · ${esc(p.tipo === 'ENTRADA' ? 'Entrada' : 'Salida')} · ${kg(p.pesoNeto, 1)} kg</option>`).join('')}
                </select>
              </div>
              <div class="campo">
                <label for="kx-documento">Documento <small>(opcional)</small></label>
                <input id="kx-documento" type="text" maxlength="40" placeholder="Requisa, boleta…">
              </div>
              <div class="campo campo--ancho">
                <label for="kx-observaciones">Observaciones <small id="kx-obs-ayuda">(opcional)</small></label>
                <textarea id="kx-observaciones" maxlength="500"></textarea>
              </div>
            </div>
            ${pre.produccionId ? `<p class="nota nota--ok"><i data-icono="factory"></i>
              <span>La bobina queda asociada a la producción en curso: cuenta como su entrada sin pesarla de nuevo.</span></p>` : ''}
          </div>
          ${pieModal('Registrar', 'save')}
        </form>`,

      alMontar(caja, cerrar) {
        const form = $('form', caja);
        const sel = id => $('#' + id, caja);
        let certificado = null;

        const tipo = () => $('input[name="kx-tipo"]:checked', caja).value;

        const pintarMaquinas = () => {
          const o = Number(sel('kx-origen').value);
          const lista = maquinas.filter(m => m.areaId === o);
          sel('kx-maquina').innerHTML = '<option value="">—</option>' +
            lista.map(m => `<option value="${m.id}">${esc(m.codigo)}${m.descripcion ? ' · ' + esc(m.descripcion) : ''}</option>`).join('');
          sel('kx-maquina').disabled = !lista.length;
        };

        const pintarRuta = () => {
          const o = centro(sel('kx-origen').value), d = centro(sel('kx-destino').value);
          const parada = (c, rol) => `
            <div class="kx-parada ${c?.clase === 'BODEGA' ? 'kx-parada--bodega' : ''} ${c ? '' : 'kx-parada--vacia'}">
              <b>${esc(c?.abreviatura || '—')}</b><span>${esc(c ? c.nombre : rol)}</span>
            </div>`;
          const peso = Number(sel('kx-peso').value);
          sel('kx-ruta').innerHTML = parada(o, 'Origen') +
            `<div class="kx-tramo">${etiquetaTipo(tipo())}<small>${peso > 0 ? kg(peso) + ' kg' : ''}</small></div>` +
            parada(d, 'Destino');
        };

        const aplicarTipo = (conservar = false) => {
          const t = tipo(), r = REGLAS[t];
          $('#kx-ayuda span', caja).textContent = r.ayuda;
          const o = sel('kx-origen'), d = sel('kx-destino');
          const oAntes = conservar ? (o.value || pre.origenId) : '', dAntes = conservar ? (d.value || pre.destinoId) : '';
          o.innerHTML = opcionesCentros(centrosDe(...r.origen), '', r.origen.length ? 'Elige el origen…' : 'Sin origen');
          d.innerHTML = opcionesCentros(centrosDe(...r.destino), '', 'Elige el destino…');
          o.disabled = !r.origen.length;
          o.value = oAntes && [...o.options].some(x => x.value === String(oAntes)) ? oAntes : porAbrev(r.origenPorDefecto) || '';
          d.value = dAntes && [...d.options].some(x => x.value === String(dAntes)) ? dAntes : porAbrev(r.destinoPorDefecto) || '';
          if (t === 'DES') d.value = porAbrev('DES');
          const conCert = r.cert !== 'no';
          sel('kx-bloque-cert').hidden = !conCert;
          sel('kx-cert-rotulo').textContent = {
            nace: '(se registra con la entrada)', usa: '(la bobina que sale)', devuelve: '(si la bobina vuelve)', opcional: '(opcional)'
          }[r.cert] || '';
          if (!conCert) sel('kx-certificado').value = '';
          const reusa = r.cert === 'usa' || r.cert === 'devuelve';
          sel('kx-peso-ayuda').textContent = reusa ? 'Con certificado se toma su peso: déjelo vacío salvo re-pesaje.' : '';
          sel('kx-peso-ob').hidden = reusa;
          sel('kx-obs-ayuda').textContent = t === 'S' ? '(obligatorio en salidas sin certificado o re-pesadas)' : '(opcional)';
          pintarMaquinas();
          pintarRuta();
          revisarCertificado();
        };

        /* El certificado decide producto y peso en salidas, traslados y devoluciones. */
        let consulta = 0;
        const revisarCertificado = async () => {
          const caja2 = sel('kx-cert-estado');
          const n = sel('kx-certificado').value.trim();
          certificado = null;
          if (!n || sel('kx-bloque-cert').hidden) { caja2.hidden = true; return; }
          const mia = ++consulta;
          try {
            const c = await API.certificadoPorNumero(n);
            if (mia !== consulta) return;
            certificado = c;
            caja2.hidden = false;
            caja2.className = 'kx-cert kx-cert--ok';
            caja2.innerHTML = `${etiquetaEstadoCert(c.estado)}
              <span><b>${kg(c.pesoKg)} kg</b> · ${esc(c.codigoContable || '')} ${esc(c.producto)}
              ${c.areaActual ? `<br><small>Ahora en ${esc(c.areaActual)}</small>` : ''}</span>`;
            const t = tipo();
            if (['S', 'TR', 'D'].includes(t)) {
              const inp = sel('kx-producto');
              const p = producto(c.productoId);
              if (p) { inp.value = nombreProducto(p); inp.dataset.id = p.id; }
              if (t !== 'D' && c.areaActualId && [...sel('kx-origen').options].some(x => x.value === String(c.areaActualId))) {
                sel('kx-origen').value = c.areaActualId;
                pintarMaquinas();
              }
              if (t === 'D' && c.areaActualId) sel('kx-origen').value = c.areaActualId;
              pintarRuta();
            }
            if (['E', 'I'].includes(t) && c.estado !== 'SIN_UBICAR') {
              caja2.className = 'kx-cert kx-cert--error';
              caja2.insertAdjacentHTML('beforeend', '<small>Este número ya tiene movimientos: un certificado nace una sola vez.</small>');
            }
          } catch (e) {
            if (mia !== consulta) return;
            caja2.hidden = false;
            const t = tipo();
            if (e.estado === 404) {
              const nace = ['E', 'I', 'D'].includes(t);
              caja2.className = nace ? 'kx-cert' : 'kx-cert kx-cert--error';
              caja2.textContent = nace ? 'Número nuevo: se registrará con este movimiento.'
                                       : 'No existe ese certificado: registre primero su entrada.';
            } else {
              caja2.className = 'kx-cert kx-cert--error';
              caja2.textContent = e.message;
            }
          }
        };

        $$('input[name="kx-tipo"]', caja).forEach(r => r.addEventListener('change', () => aplicarTipo()));
        sel('kx-origen').addEventListener('change', () => { pintarMaquinas(); pintarRuta(); });
        sel('kx-destino').addEventListener('change', pintarRuta);
        sel('kx-peso').addEventListener('input', pintarRuta);
        sel('kx-certificado').addEventListener('change', revisarCertificado);
        enlazarProducto(sel('kx-producto'));

        // Cantidad × kg por unidad (del producto o de la unidad) propone el peso.
        const proponerPeso = () => {
          const cant = Number(sel('kx-cantidad').value);
          const p = leerProducto(sel('kx-producto'));
          const u = sel('kx-unidad').selectedOptions[0];
          const factor = Number(u?.dataset.factor) || (p?.unidadId && String(p.unidadId) === u?.value ? p.kgPorUnidad : null) || p?.kgPorUnidad;
          const ayuda = sel('kx-cantidad-ayuda');
          if (cant > 0 && factor) {
            const prop = Math.round(cant * factor * 100) / 100;
            ayuda.innerHTML = `≈ ${kg(prop)} kg · <button type="button" class="btn btn--fantasma btn--sm" data-usar>Usar</button>`;
            $('[data-usar]', ayuda).addEventListener('click', () => { sel('kx-peso').value = prop; pintarRuta(); });
          } else ayuda.textContent = '';
        };
        sel('kx-cantidad').addEventListener('input', proponerPeso);
        sel('kx-unidad').addEventListener('change', proponerPeso);
        sel('kx-pesaje').addEventListener('change', () => {
          const o = sel('kx-pesaje').selectedOptions[0];
          if (o?.dataset.neto) { sel('kx-peso').value = o.dataset.neto; pintarRuta(); }
        });

        aplicarTipo(true);
        if (pre.origenId) sel('kx-origen').value = pre.origenId;
        if (pre.destinoId) sel('kx-destino').value = pre.destinoId;
        pintarMaquinas();
        pintarRuta();

        form.addEventListener('submit', async ev => {
          ev.preventDefault();
          const p = leerProducto(sel('kx-producto'));
          if (!p) {
            marcarCampos({ campos: { productoId: 'Elige un producto del catálogo' } }, { productoId: 'kx-producto' }, form);
            return aviso('Falta el producto', 'Escribe el Id KARDEX, el código contable o la descripción', 'error');
          }
          const num = x => x === '' ? null : Number(x);
          const datos = {
            tipo: tipo(),
            fecha: sel('kx-fecha').value,
            productoId: p.id,
            origenId: num(sel('kx-origen').value),
            destinoId: num(sel('kx-destino').value),
            pesoKg: num(sel('kx-peso').value),
            cantidad: num(sel('kx-cantidad').value),
            unidadId: num(sel('kx-unidad').value),
            certificado: sel('kx-bloque-cert').hidden ? null : (sel('kx-certificado').value.trim() || null),
            pesajeId: num(sel('kx-pesaje').value),
            produccionId: pre.produccionId || null,
            maquinaId: num(sel('kx-maquina').value),
            turno: sel('kx-turno').value || null,
            documento: valor(caja, 'kx-documento') || null,
            observaciones: valor(caja, 'kx-observaciones') || null
          };
          try {
            guardado = await conCarga($('button[type="submit"]', form), () => API.registrarMovimiento(datos));
            aviso('Movimiento registrado',
              `${TIPOS[guardado.tipo].nombre} · ${kg(guardado.pesoKg)} kg${guardado.certificado ? ' · cert. ' + guardado.certificado : ''}`, 'ok');
            Estado.emitir('kardex', guardado);
            cerrar();
          } catch (error) {
            aviso('No se registró', error.message, 'error');
            marcarCampos(error, {
              tipo: 'kx-fecha', fecha: 'kx-fecha', productoId: 'kx-producto', origenId: 'kx-origen', destinoId: 'kx-destino',
              pesoKg: 'kx-peso', cantidad: 'kx-cantidad', certificado: 'kx-certificado', turno: 'kx-turno',
              maquinaId: 'kx-maquina', pesajeId: 'kx-pesaje', observaciones: 'kx-observaciones', produccionId: 'kx-fecha'
            }, form);
          }
        });
      }
    });
  });
}

/* ============================================================================
 *  TRAZABILIDAD DE UN CERTIFICADO
 * ==========================================================================*/

/** La ruta de la bobina: cada parada es un centro, cada tramo un movimiento. */
export function rutaCertificado(c) {
  const vigentes = (c.movimientos || []).filter(m => !m.anuladoEn);
  if (!vigentes.length) return '<p class="nota"><i data-icono="info"></i><span>Sin movimientos vigentes.</span></p>';
  const abrev = txt => (txt || '—').split(' · ')[0];
  const nombre = txt => (txt || '').split(' · ').slice(1).join(' · ');
  const parada = (txt, actual) => `
    <div class="kx-parada ${actual ? 'kx-parada--actual' : ''} ${/^(SEM|DES|PT)$/.test(abrev(txt)) ? 'kx-parada--bodega' : ''}">
      <b>${esc(abrev(txt))}</b><span>${esc(nombre(txt) || (txt ? '' : 'Sin origen'))}</span>
    </div>`;
  let html = parada(vigentes[0].origen, false);
  vigentes.forEach((m, i) => {
    html += `<div class="kx-tramo">${etiquetaTipo(m.tipo)}<small>${fechaCorta(m.fecha)} · ${kg(m.pesoKg, 0)} kg</small></div>`;
    html += parada(m.destino, i === vigentes.length - 1);
  });
  return `<div class="kx-ruta">${html}</div>`;
}

export async function verCertificado(numeroOId, { porId = false } = {}) {
  let c;
  try {
    c = porId ? await API.certificado(numeroOId) : await API.certificadoPorNumero(numeroOId);
  } catch (e) {
    return aviso('Certificado no encontrado', e.message, 'error');
  }
  await catalogoKardex();

  abrirModal({
    ancho: 'ancho',
    html: `
      ${cabezaModal({ sello: c.estado === 'EN_BODEGA' ? 'ok' : 'info', icono: 'file-check',
                      titulo: `Certificado ${c.numero}`, texto: c.producto })}
      <div class="modal__cuerpo kx-modal">
        <dl class="kx-cifras">
          <div><dt>Estado</dt><dd class="t">${etiquetaEstadoCert(c.estado)}</dd></div>
          <div><dt>Peso certificado</dt><dd>${kg(c.pesoKg)}<small>kg</small></dd></div>
          <div><dt>Ubicación</dt><dd class="t">${esc(c.areaActual || '—')}</dd></div>
          <div><dt>Código contable</dt><dd class="t">${esc(c.codigoContable || '—')}</dd></div>
          <div><dt>Emitido por</dt><dd class="t">${esc(c.areaEmisora || '—')}</dd></div>
          <div><dt>Fecha</dt><dd class="t">${fechaCorta(c.fecha)}</dd></div>
        </dl>
        <h4 class="kx-sub-titulo">Recorrido de la bobina</h4>
        ${rutaCertificado(c)}
        ${c.alertas?.length ? `<div class="nota nota--ambar"><i data-icono="triangle-alert"></i>
          <span>${c.alertas.map(esc).join('<br>')}</span></div>` : ''}
        ${tabla([
          { titulo: 'Fecha', valor: m => fechaCorta(m.fecha) },
          { titulo: 'Tipo', valor: m => m.tipo, html: m => etiquetaTipo(m.tipo) },
          { titulo: 'Origen', valor: m => m.origen },
          { titulo: 'Destino', valor: m => m.destino },
          { titulo: 'kg', num: true, valor: m => kg(m.pesoKg) },
          { titulo: 'Turno', valor: m => m.turno || '—' },
          { titulo: 'Registro', valor: m => m.registro === 'IMPORTACION' ? `Importado (fila ${m.filaOrigen})` : m.creadoPor },
          { titulo: 'Estado', valor: m => m.anuladoEn ? 'Anulado' : 'Vigente',
            html: m => m.anuladoEn ? `<span class="etiqueta etiqueta--error" title="${esc(m.motivoAnulacion || '')}">Anulado</span>` : '<span class="etiqueta etiqueta--ok">Vigente</span>' }
        ], (c.movimientos || []).map(m => ({ ...m, __attrs: m.anuladoEn ? 'class="kx-anulado"' : '' })), { vacioTexto: 'Sin movimientos' })}
        <div class="rejilla rejilla--2" style="margin-top:14px">
          <div class="campo">
            <label>Pesaje del sistema relacionado</label>
            <input type="text" readonly value="${esc(c.pesajeId ? 'Pesaje #' + c.pesajeId : 'Ninguno')}">
          </div>
          <div class="campo">
            <label>Registrado</label>
            <input type="text" readonly value="${esc((c.registro === 'IMPORTACION' ? 'Importado del Excel · ' : '') + (c.creadoPor || '') + ' · ' + fechaHora(c.creadoEn))}">
          </div>
          ${c.observaciones ? `<div class="campo campo--ancho"><label>Observaciones</label><textarea readonly>${esc(c.observaciones)}</textarea></div>` : ''}
        </div>
      </div>
      <div class="modal__pie">
        ${puede('CORREGIR') && !c.movimientos?.some(m => !m.anuladoEn) && c.estado !== 'ANULADO'
          ? '<button type="button" class="btn btn--peligro" data-anular><i data-icono="ban"></i> Anular certificado</button>' : ''}
        ${puede('REGISTRAR_MOVIMIENTOS') && c.estado === 'EN_BODEGA'
          ? '<button type="button" class="btn btn--linea" data-salida><i data-icono="arrow-up-from-line"></i> Registrar salida</button>' : ''}
        ${puede('REGISTRAR_MOVIMIENTOS') && c.estado === 'EN_PLANTA'
          ? '<button type="button" class="btn btn--linea" data-devolver><i data-icono="rotate-ccw"></i> Registrar devolución</button>' : ''}
        <button type="button" class="btn btn--primario" data-cerrar>Cerrar</button>
      </div>`,
    alMontar(caja, cerrar) {
      $('[data-salida]', caja)?.addEventListener('click', () => {
        cerrar();
        registrarMovimiento({ tipo: 'S', certificado: c.numero, productoId: c.productoId, origenId: c.areaActualId });
      });
      $('[data-devolver]', caja)?.addEventListener('click', () => {
        cerrar();
        registrarMovimiento({ tipo: 'D', certificado: c.numero, productoId: c.productoId, origenId: c.areaActualId, pesoKg: c.pesoKg });
      });
      $('[data-anular]', caja)?.addEventListener('click', async () => {
        const motivo = await pedirTexto({ titulo: `Anular certificado ${c.numero}`, texto: 'El número queda registrado como anulado.', aceptar: 'Anular' });
        if (!motivo) return;
        try {
          await API.anularCertificado(c.id, motivo);
          aviso('Certificado anulado', c.numero, 'ok');
          Estado.emitir('kardex');
          cerrar();
        } catch (e) { aviso('No se anuló', e.message, 'error'); }
      });
    }
  });
}

/* ============================================================================
 *  REGISTRAR UN CERTIFICADO (sin movimiento)
 * ==========================================================================*/

export async function registrarCertificado() {
  const cat = await catalogoKardex();
  let pesajes = [];
  try { ({ datos: pesajes } = await API.listarPesajes({ desde: hoyISO(-7), hasta: hoyISO(), porPagina: 100 })); } catch { /* opcional */ }
  abrirModal({
    html: `
      ${cabezaModal({ sello: 'ok', icono: 'file-check', titulo: 'Registrar certificado',
                      texto: 'Con el número que emitió la planta. Su ubicación la darán los movimientos.' })}
      <form novalidate>
        <div class="modal__cuerpo kx-modal">
          <div class="rejilla rejilla--2">
            <div class="campo">
              <label for="rc-numero">Número <span class="obligatorio">*</span></label>
              <input id="rc-numero" type="text" required maxlength="20" spellcheck="false">
            </div>
            <div class="campo">
              <label for="rc-fecha">Fecha <span class="obligatorio">*</span></label>
              <input id="rc-fecha" type="date" required value="${hoyISO()}">
            </div>
            ${campoProducto({ id: 'rc-producto' })}
            <div class="campo">
              <label for="rc-peso">Peso certificado (kg) <span class="obligatorio">*</span></label>
              <input id="rc-peso" type="number" required min="0.01" step="0.01">
            </div>
            <div class="campo">
              <label for="rc-emisora">Planta que lo emitió</label>
              <select id="rc-emisora">${opcionesCentros(centrosDe('PLANTA', 'ORIGEN'), '', 'Sin indicar')}</select>
            </div>
            <div class="campo campo--ancho">
              <label for="rc-pesaje">Pesaje del sistema relacionado <small>(opcional)</small></label>
              <select id="rc-pesaje">
                <option value="">Ninguno</option>
                ${pesajes.map(p => `<option value="${p.id}" data-neto="${p.pesoNeto}">${esc(p.folio)} · ${kg(p.pesoNeto, 1)} kg · ${esc(p.producto || '')}</option>`).join('')}
              </select>
            </div>
            <div class="campo campo--ancho">
              <label for="rc-obs">Observaciones <small>(opcional)</small></label>
              <textarea id="rc-obs" maxlength="500"></textarea>
            </div>
          </div>
        </div>
        ${pieModal('Registrar', 'save')}
      </form>`,
    alMontar(caja, cerrar) {
      enlazarProducto($('#rc-producto', caja));
      $('#rc-pesaje', caja).addEventListener('change', ev => {
        const n = ev.target.selectedOptions[0]?.dataset.neto;
        if (n) $('#rc-peso', caja).value = n;
      });
      $('form', caja).addEventListener('submit', async ev => {
        ev.preventDefault();
        const p = leerProducto($('#rc-producto', caja));
        const datos = {
          numero: valor(caja, 'rc-numero'), fecha: valor(caja, 'rc-fecha'), productoId: p?.id ?? null,
          pesoKg: Number(valor(caja, 'rc-peso')) || null,
          areaEmisoraId: Number(valor(caja, 'rc-emisora')) || null,
          pesajeId: Number(valor(caja, 'rc-pesaje')) || null,
          observaciones: valor(caja, 'rc-obs') || null
        };
        try {
          const c = await conCarga($('button[type="submit"]', caja), () => API.registrarCertificado(datos));
          aviso('Certificado registrado', `${c.numero} · ${kg(c.pesoKg)} kg`, 'ok');
          Estado.emitir('kardex');
          cerrar();
        } catch (e) {
          aviso('No se registró', e.message, 'error');
          marcarCampos(e, { numero: 'rc-numero', productoId: 'rc-producto', pesoKg: 'rc-peso', fecha: 'rc-fecha', pesajeId: 'rc-pesaje' }, caja);
        }
      });
    }
  });
  return cat;
}

/* ============================================================================
 *  FICHA DE UN MOVIMIENTO
 * ==========================================================================*/

export function verMovimiento(m) {
  abrirModal({
    html: `
      ${cabezaModal({ sello: m.anuladoEn ? 'ambar' : 'info', icono: TIPOS[m.tipo]?.icono || 'clipboard-list',
                      titulo: `${TIPOS[m.tipo]?.nombre || m.tipo} · ${kg(m.pesoKg)} kg`,
                      texto: `${fechaCorta(m.fecha)} · ${m.producto}` })}
      <form novalidate>
        <div class="modal__cuerpo kx-modal">
          <div class="kx-ruta">
            <div class="kx-parada"><b>${esc((m.origen || '—').split(' · ')[0])}</b><span>${esc((m.origen || 'Sin origen').split(' · ').slice(1).join(' · '))}</span></div>
            <div class="kx-tramo">${etiquetaTipo(m.tipo)}<small>${kg(m.pesoKg)} kg</small></div>
            <div class="kx-parada"><b>${esc((m.destino || '—').split(' · ')[0])}</b><span>${esc((m.destino || 'Sin destino').split(' · ').slice(1).join(' · '))}</span></div>
          </div>
          <dl class="kx-cifras">
            <div><dt>Producto</dt><dd class="t">${esc(m.codigoContable || '')} ${esc(m.producto)}</dd></div>
            <div><dt>Certificado</dt><dd class="t">${m.certificado ? `<button type="button" class="btn btn--fantasma btn--sm" data-cert>${esc(m.certificado)}</button>` : '—'}</dd></div>
            <div><dt>Turno · máquina</dt><dd class="t">${esc(m.turno || '—')} · ${esc(m.maquina || '—')}</dd></div>
            <div><dt>Cantidad</dt><dd class="t">${m.cantidad != null ? kg(m.cantidad) + ' ' + esc(m.unidad || '') : '—'}</dd></div>
            <div><dt>Registrado por</dt><dd class="t" style="font-size:13px">${esc(m.registro === 'IMPORTACION' ? `Importación (fila ${m.filaOrigen})` : m.creadoPor)}<br>${fechaHora(m.creadoEn)}</dd></div>
            ${m.pesajeId ? `<div><dt>Pesaje</dt><dd class="t">#${m.pesajeId}</dd></div>` : ''}
            ${m.produccionId ? `<div><dt>Producción</dt><dd class="t">#${m.produccionId}</dd></div>` : ''}
          </dl>
          ${m.anuladoEn ? `<p class="nota nota--ambar"><i data-icono="ban"></i><span>Anulado por ${esc(m.anuladoPor)} el ${fechaHora(m.anuladoEn)}: ${esc(m.motivoAnulacion || '')}</span></p>` : `
          <div class="rejilla rejilla--2">
            <div class="campo">
              <label for="vm-documento">Documento</label>
              <input id="vm-documento" type="text" maxlength="40" value="${esc(m.documento || '')}" ${puede('REGISTRAR_MOVIMIENTOS') ? '' : 'readonly'}>
            </div>
            <div class="campo">
              <label for="vm-turno">Turno</label>
              <select id="vm-turno" ${puede('REGISTRAR_MOVIMIENTOS') ? '' : 'disabled'}>
                ${['', 'A', 'B'].map(t => `<option value="${t}" ${t === (m.turno || '') ? 'selected' : ''}>${t || '—'}</option>`).join('')}
              </select>
            </div>
            <div class="campo campo--ancho">
              <label for="vm-obs">Observaciones</label>
              <textarea id="vm-obs" maxlength="500" ${puede('REGISTRAR_MOVIMIENTOS') ? '' : 'readonly'}>${esc(m.observaciones || '')}</textarea>
            </div>
          </div>
          <p class="nota"><i data-icono="lock"></i><span>Producto, centros y peso no se editan: si están mal, se anula y se registra de nuevo.</span></p>`}
        </div>
        <div class="modal__pie">
          ${!m.anuladoEn && puede('CORREGIR') ? '<button type="button" class="btn btn--peligro" data-anular><i data-icono="ban"></i> Anular</button>' : ''}
          <button type="button" class="btn btn--fantasma" data-cerrar>Cerrar</button>
          ${!m.anuladoEn && puede('REGISTRAR_MOVIMIENTOS') ? '<button type="submit" class="btn btn--primario"><i data-icono="save"></i> Guardar cambios</button>' : ''}
        </div>
      </form>`,
    alMontar(caja, cerrar) {
      $('[data-cert]', caja)?.addEventListener('click', () => { cerrar(); verCertificado(m.certificado); });
      $('[data-anular]', caja)?.addEventListener('click', async () => {
        const motivo = await pedirTexto({ titulo: 'Anular movimiento', texto: 'Los saldos se recalculan sin este movimiento.', aceptar: 'Anular' });
        if (!motivo) return;
        try {
          await API.anularMovimiento(m.id, motivo);
          aviso('Movimiento anulado', `${TIPOS[m.tipo].nombre} · ${kg(m.pesoKg)} kg`, 'ok');
          Estado.emitir('kardex');
          cerrar();
        } catch (e) { aviso('No se anuló', e.message, 'error'); }
      });
      $('form', caja).addEventListener('submit', async ev => {
        ev.preventDefault();
        try {
          await conCarga($('button[type="submit"]', caja), () => API.corregirMovimiento(m.id, {
            documento: valor(caja, 'vm-documento'), observaciones: valor(caja, 'vm-obs'), turno: valor(caja, 'vm-turno')
          }));
          aviso('Movimiento actualizado', '', 'ok');
          Estado.emitir('kardex');
          cerrar();
        } catch (e) { aviso('No se guardó', e.message, 'error'); }
      });
    }
  });
}

