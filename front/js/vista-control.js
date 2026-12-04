/* ============================================================================
 *  INCASA · js/vista-control.js
 *  ---------------------------------------------------------------------------
 *  Control de inventario del KARDEX:
 *    Periodos ............ cierre mensual (inventario final) y reapertura
 *    Inventario físico ... conteo contra el KARDEX a una fecha de corte (N Lev Fis)
 *    Importar KARDEX ..... carga de la hoja Movimientos del Excel (CSV)
 *  ==========================================================================*/

import { API } from './api.js';
import { Estado } from './estado.js';
import { montarIconos } from './iconos.js';
import { $, $$, esc, aviso, puede, hoyISO, miles, confirmar, abrirModal, fechaHora } from './ui.js';
import {
  catalogoKardex, opcionesBodegas, idSem, kg, ton, fechaCorta, tabla, valor, montarPestanas, cargando,
  falloCarga, notas, campoProducto, enlazarProducto, leerProducto, cabezaModal, pieModal, conCarga, pedirTexto
} from './kardex-comun.js';
import { modalAplicado } from './vista-kardex.js';

const MESES = ['enero', 'febrero', 'marzo', 'abril', 'mayo', 'junio', 'julio', 'agosto', 'septiembre', 'octubre', 'noviembre', 'diciembre'];

export const VistaControl = {
  raiz: null,
  pestanas: null,

  async montar(raiz) {
    this.raiz = raiz;
    cargando(raiz, 'Cargando…');
    try { await catalogoKardex(); }
    catch (e) { return falloCarga(raiz, e, () => this.montar(raiz)); }
    this.pestanas = montarPestanas(raiz, {
      clave: 'control', rotulo: 'KARDEX · cierres, conteos e importación', titulo: 'Control de inventario', puede,
      pestanas: [
        { id: 'periodos', texto: 'Periodos', icono: 'calendar-days', pintar: pintarPeriodos },
        { id: 'fisico', texto: 'Inventario físico', icono: 'clipboard-list', pintar: pintarConteos },
        { id: 'aplicado', texto: 'Consumo contable', icono: 'file-text', permiso: 'GESTIONAR_INVENTARIO', pintar: pintarAplicado },
        { id: 'importar', texto: 'Importar KARDEX', icono: 'arrow-down-to-line', permiso: 'GESTIONAR_INVENTARIO', pintar: pintarImportar }
      ]
    });
  },

  alMostrar() { this.pestanas?.recargar(); }
};

/* ============================================================================
 *  PERIODOS
 * ==========================================================================*/

export async function pintarPeriodos(panel, ctx) {
  cargando(panel);
  let lista;
  try { lista = await API.periodos(); }
  catch (e) { return falloCarga(panel, e, () => pintarPeriodos(panel, ctx)); }
  if (!ctx.vigente()) return;
  const gestiona = puede('GESTIONAR_INVENTARIO');
  panel.innerHTML = `
    <div class="tarjeta">
      <div class="kx-cabeza">
        <div><h3>Meses del KARDEX</h3>
        <p>Cerrar un mes guarda su inventario final y bloquea movimientos con fecha dentro de él.</p></div>
        ${gestiona ? `<div class="acciones">
          <input id="pe-mes" type="month" aria-label="Mes a cerrar" value="${hoyISO().slice(0, 7)}">
          <button class="btn btn--primario" id="pe-cerrar"><i data-icono="lock"></i> Cerrar mes</button></div>` : ''}
      </div>
      ${tabla([
        { titulo: 'Periodo', valor: p => `${MESES[p.mes - 1]} ${p.anio}`, html: p => `<b>${esc(MESES[p.mes - 1])} ${p.anio}</b>` },
        { titulo: 'Estado', valor: p => p.estado,
          html: p => `<span class="etiqueta etiqueta--${p.estado === 'CERRADO' ? 'neutra' : 'ok'}">${p.estado === 'CERRADO' ? 'Cerrado' : 'Abierto'}</span>` },
        { titulo: 'Movimientos', num: true, valor: p => miles(p.movimientos) },
        { titulo: 'Inventario final', num: true, valor: p => p.estado === 'CERRADO' ? `${kg(p.existenciaFinalKg, 0)} kg` : '—' },
        { titulo: 'Cerrado por', valor: p => p.cerradoPor ? `${p.cerradoPor} · ${fechaHora(p.cerradoEn)}` : '—' },
        { titulo: 'Observaciones', clase: 'kx-texto', valor: p => p.observaciones || '' },
        { titulo: '', valor: () => '', html: p => !gestiona ? '' : p.estado === 'CERRADO'
            ? `<button class="btn btn--linea btn--sm" data-reabrir="${p.anio}-${p.mes}"><i data-icono="rotate-ccw"></i> Reabrir</button>`
            : `<button class="btn btn--linea btn--sm" data-cerrar-mes="${p.anio}-${p.mes}"><i data-icono="lock"></i> Cerrar</button>` }
      ], lista, { vacioTexto: 'Aún no hay movimientos en el KARDEX' })}
    </div>`;
  montarIconos(panel);

  const cerrar = async (anio, mes) => {
    const ok = await confirmar({ titulo: `Cerrar ${MESES[mes - 1]} ${anio}`,
      mensaje: 'Se guardará el inventario final del mes y no se podrán registrar ni anular movimientos con esa fecha.',
      textoAceptar: 'Cerrar mes', peligro: false });
    if (!ok) return;
    try {
      await API.cerrarPeriodo(anio, mes, null);
      aviso('Periodo cerrado', `${MESES[mes - 1]} ${anio}`, 'ok');
      pintarPeriodos(panel, ctx);
    } catch (e) { aviso('No se cerró', e.message, 'error'); }
  };
  $('#pe-cerrar', panel)?.addEventListener('click', () => {
    const [a, m] = valor(panel, 'pe-mes').split('-').map(Number);
    if (a) cerrar(a, m);
  });
  panel.onclick = async ev => {
    const c = ev.target.closest('[data-cerrar-mes]');
    if (c) { const [a, m] = c.dataset.cerrarMes.split('-').map(Number); return cerrar(a, m); }
    const r = ev.target.closest('[data-reabrir]');
    if (!r) return;
    const [a, m] = r.dataset.reabrir.split('-').map(Number);
    const motivo = await pedirTexto({ titulo: `Reabrir ${MESES[m - 1]} ${a}`, texto: 'Queda en la auditoría.', aceptar: 'Reabrir' });
    if (!motivo) return;
    try {
      await API.reabrirPeriodo(a, m, motivo);
      aviso('Periodo reabierto', `${MESES[m - 1]} ${a}`, 'ok');
      pintarPeriodos(panel, ctx);
    } catch (e) { aviso('No se reabrió', e.message, 'error'); }
  };
}

/* ============================================================================
 *  INVENTARIO FÍSICO
 * ==========================================================================*/

const ESTADO_CONTEO = {
  BORRADOR: ['Borrador', 'ambar'], CERRADO: ['Cerrado', 'neutra'], AJUSTADO: ['Ajustado', 'ok'], ANULADO: ['Anulado', 'error']
};
const etiquetaConteo = e => `<span class="etiqueta etiqueta--${ESTADO_CONTEO[e]?.[1] || 'neutra'}">${esc(ESTADO_CONTEO[e]?.[0] || e)}</span>`;

export async function pintarConteos(panel, ctx) {
  cargando(panel);
  let lista;
  try { lista = await API.conteos(); }
  catch (e) { return falloCarga(panel, e, () => pintarConteos(panel, ctx)); }
  if (!ctx.vigente()) return;
  const gestiona = puede('GESTIONAR_INVENTARIO');
  panel.innerHTML = `
    <div class="tarjeta">
      <div class="kx-cabeza">
        <div><h3>Inventarios físicos</h3>
        <p>Lo contado en bodega contra el saldo del KARDEX a la misma fecha de corte.</p></div>
        ${gestiona ? `<div class="acciones"><button class="btn btn--primario" id="cf-nuevo"><i data-icono="plus"></i> Nuevo inventario</button></div>` : ''}
      </div>
      ${tabla([
        { titulo: 'Corte', valor: c => fechaCorta(c.fechaCorte), html: c => `<b>${fechaCorta(c.fechaCorte)}</b>` },
        { titulo: 'Bodega', valor: c => c.area },
        { titulo: 'Estado', valor: c => c.estado, html: c => etiquetaConteo(c.estado) },
        { titulo: 'Físico', num: true, valor: c => kg(c.totalFisico, 0) },
        { titulo: 'KARDEX', num: true, valor: c => c.estado === 'BORRADOR' ? '—' : kg(c.totalKardex, 0) },
        { titulo: 'Diferencia', num: true, valor: c => c.estado === 'BORRADOR' ? '—' : kg(c.totalDiferencia, 0) },
        { titulo: 'Creado por', valor: c => c.creadoPor }
      ], lista.map(c => ({ ...c, __attrs: `data-clic data-id="${c.id}"` })), { vacioTexto: 'Todavía no se ha registrado ningún inventario físico' })}
    </div>`;
  montarIconos(panel);
  $('#cf-nuevo', panel)?.addEventListener('click', () => nuevoConteo(id => abrirConteo(id, () => pintarConteos(panel, ctx))));
  panel.onclick = ev => {
    const f = ev.target.closest('tr[data-id]');
    if (f) abrirConteo(Number(f.dataset.id), () => pintarConteos(panel, ctx));
  };
}

function nuevoConteo(alCrear) {
  abrirModal({
    ancho: 'angosto',
    html: `
      ${cabezaModal({ sello: 'ok', icono: 'clipboard-list', titulo: 'Nuevo inventario físico', texto: 'Elige la bodega y la fecha del conteo' })}
      <form novalidate>
        <div class="modal__cuerpo kx-modal"><div class="rejilla rejilla--1">
          <div class="campo"><label for="nc-bodega">Bodega</label><select id="nc-bodega">${opcionesBodegas(idSem())}</select></div>
          <div class="campo"><label for="nc-fecha">Fecha de corte</label><input id="nc-fecha" type="date" required value="${hoyISO()}" max="${hoyISO()}"></div>
          <div class="campo"><label for="nc-obs">Observaciones</label><textarea id="nc-obs" maxlength="500"></textarea></div>
        </div></div>
        ${pieModal('Crear', 'plus')}
      </form>`,
    alMontar(caja, cerrar) {
      $('form', caja).addEventListener('submit', async ev => {
        ev.preventDefault();
        try {
          const c = await conCarga($('button[type="submit"]', caja), () => API.crearConteo({
            areaId: Number(valor(caja, 'nc-bodega')), fechaCorte: valor(caja, 'nc-fecha'), observaciones: valor(caja, 'nc-obs') || null }));
          cerrar();
          alCrear(c.id);
        } catch (e) { aviso('No se creó', e.message, 'error'); }
      });
    }
  });
}

async function abrirConteo(id, alCambiar) {
  let c;
  try { c = await API.conteo(id); } catch (e) { return aviso('No se abrió el inventario', e.message, 'error'); }
  const gestiona = puede('GESTIONAR_INVENTARIO');
  const borrador = c.estado === 'BORRADOR';
  abrirModal({
    ancho: 'ancho',
    html: `
      ${cabezaModal({ sello: borrador ? 'ambar' : 'info', icono: 'clipboard-list',
                      titulo: `Inventario físico · ${c.area}`, texto: `Corte al ${fechaCorta(c.fechaCorte)} · ${ESTADO_CONTEO[c.estado][0]}` })}
      <div class="modal__cuerpo kx-modal">
        <dl class="kx-cifras">
          <div><dt>Físico contado</dt><dd>${kg(c.totalFisico, 0)}<small>kg</small></dd></div>
          <div><dt>Según KARDEX</dt><dd>${borrador ? '—' : kg(c.totalKardex, 0)}<small>${borrador ? 'al cerrar' : 'kg'}</small></dd></div>
          <div class="${!borrador && Math.abs(c.totalDiferencia) > 0.5 ? 'kx-alerta' : ''}"><dt>Diferencia</dt><dd>${borrador ? '—' : kg(c.totalDiferencia, 0)}<small>kg</small></dd></div>
        </dl>
        ${borrador && gestiona ? `
          <form id="cf-linea" class="filtros" style="padding:0 0 12px" novalidate>
            <div style="flex:3 1 320px">${campoProducto({ id: 'cf-producto' })}</div>
            <div class="campo"><label for="cf-kg">kg contados</label><input id="cf-kg" type="number" min="0" step="0.01" required></div>
            <div class="campo"><label for="cf-obs">Nota</label><input id="cf-obs" type="text" maxlength="300"></div>
            <button class="btn btn--primario" type="submit"><i data-icono="plus"></i> Agregar</button>
          </form>` : ''}
        ${tabla([
          { titulo: 'Código', valor: l => l.codigoContable || '' },
          { titulo: 'Producto', clase: 'kx-texto', valor: l => l.producto },
          { titulo: 'Físico', num: true, valor: l => kg(l.kgFisico) },
          { titulo: 'KARDEX', num: true, valor: l => l.kgKardex == null ? '—' : kg(l.kgKardex) },
          { titulo: 'Diferencia', num: true, valor: l => l.diferencia == null ? '—' : kg(l.diferencia),
            html: l => l.diferencia == null ? '—' : `<span class="${l.diferencia < -0.005 ? 'kx-neg' : l.diferencia > 0.005 ? 'kx-pos' : ''}">${kg(l.diferencia)}</span>` },
          { titulo: 'Nota', clase: 'kx-texto', valor: l => l.observaciones || '' },
          { titulo: '', valor: () => '', html: l => borrador && gestiona
              ? `<button type="button" class="btn-icono btn-icono--peligro" data-quitar="${l.id}" aria-label="Quitar línea"><i data-icono="x"></i></button>` : '' }
        ], c.lineas, { vacioTexto: 'Agrega lo contado producto por producto' })}
        ${notas(borrador
          ? ['Al cerrar se calcula el saldo del KARDEX a la fecha de corte; lo que el KARDEX tenga y no se haya contado entra con físico 0.']
          : c.estado === 'CERRADO' ? ['Ajustar genera un movimiento AJ por cada diferencia, con fecha de corte. Es opcional y queda en la auditoría.'] : [])}
      </div>
      <div class="modal__pie">
        ${gestiona && (borrador || c.estado === 'CERRADO') ? '<button type="button" class="btn btn--peligro" data-anular><i data-icono="ban"></i> Anular</button>' : ''}
        <button type="button" class="btn btn--fantasma" data-cerrar>Cerrar</button>
        ${gestiona && borrador ? '<button type="button" class="btn btn--primario" data-fijar><i data-icono="lock"></i> Cerrar conteo</button>' : ''}
        ${gestiona && c.estado === 'CERRADO' ? '<button type="button" class="btn btn--ambar" data-ajustar><i data-icono="scale"></i> Ajustar KARDEX al físico</button>' : ''}
      </div>`,
    alMontar(caja, cerrarModal) {
      const recargar = () => { cerrarModal(); alCambiar?.(); abrirConteo(id, alCambiar); };
      const prod = $('#cf-producto', caja);
      if (prod) enlazarProducto(prod);
      $('#cf-linea', caja)?.addEventListener('submit', async ev => {
        ev.preventDefault();
        const p = leerProducto(prod);
        const kgv = valor(caja, 'cf-kg');
        if (!p || kgv === '') return aviso('Faltan datos', 'Elige el producto e indica los kg contados', 'error');
        try {
          await API.capturarConteo(id, [{ productoId: p.id, kgFisico: Number(kgv), observaciones: valor(caja, 'cf-obs') || null }]);
          recargar();
        } catch (e) { aviso('No se agregó', e.message, 'error'); }
      });
      $$('[data-quitar]', caja).forEach(b => b.addEventListener('click', async () => {
        try { await API.quitarLineaConteo(id, b.dataset.quitar); recargar(); }
        catch (e) { aviso('No se quitó', e.message, 'error'); }
      }));
      $('[data-fijar]', caja)?.addEventListener('click', async () => {
        try { await API.cerrarConteo(id); aviso('Conteo cerrado', 'Diferencias calculadas contra el KARDEX', 'ok'); recargar(); }
        catch (e) { aviso('No se cerró', e.message, 'error'); }
      });
      $('[data-ajustar]', caja)?.addEventListener('click', async () => {
        const motivo = await pedirTexto({ titulo: 'Ajustar el KARDEX al conteo físico',
          texto: 'Se registrará un ajuste (AJ) por cada diferencia.', aceptar: 'Ajustar', peligro: true });
        if (!motivo) return;
        try { await API.ajustarConteo(id, motivo); aviso('KARDEX ajustado', 'Se registraron los ajustes', 'ok'); Estado.emitir('kardex'); recargar(); }
        catch (e) { aviso('No se ajustó', e.message, 'error'); }
      });
      $('[data-anular]', caja)?.addEventListener('click', async () => {
        if (!await confirmar({ titulo: 'Anular inventario físico', mensaje: 'El conteo queda anulado y no se usa.' })) return;
        try { await API.anularConteo(id); cerrarModal(); alCambiar?.(); }
        catch (e) { aviso('No se anuló', e.message, 'error'); }
      });
    }
  });
}

/* ============================================================================
 *  CONSUMO CONTABLE (registro libre; desde Reportes se registra por fila)
 * ==========================================================================*/

function pintarAplicado(panel) {
  panel.innerHTML = `
    <div class="tarjeta kx-pad">
      <h3 class="kx-sub-titulo">Consumo aplicado en el sistema contable</h3>
      <p class="nota"><i data-icono="info"></i><span>Es la columna «SISTEMA» de la hoja CONS: lo que contabilidad ya descargó.
        El reporte <b>Reportes del KARDEX → Consumo por aplicar</b> lo resta del consumo real y permite registrarlo fila por fila.</span></p>
      <div class="filtros" style="padding:12px 0 0">
        <div class="campo"><label for="ap-mes">Mes</label><input id="ap-mes" type="month" value="${hoyISO().slice(0, 7)}"></div>
        <button class="btn btn--primario" id="ap-nuevo"><i data-icono="plus"></i> Registrar consumo aplicado</button>
      </div>
    </div>`;
  montarIconos(panel);
  $('#ap-nuevo', panel).addEventListener('click', () => {
    const [a, m] = valor(panel, 'ap-mes').split('-').map(Number);
    if (a) modalAplicado([a, m], null, () => {});
  });
}

/* ============================================================================
 *  IMPORTAR LA HOJA MOVIMIENTOS
 * ==========================================================================*/

export async function pintarImportar(panel, ctx) {
  let historial = [];
  try { historial = await API.importaciones(); } catch { /* se muestra vacío */ }
  if (!ctx.vigente()) return;
  panel.innerHTML = `
    <div class="tarjeta kx-pad kx-carga-excel">
      <h3 class="kx-sub-titulo">Datos registrados en «KARDEX Noviembre 3»</h3>
      <p class="nota"><i data-icono="info"></i><span>
        Carga de una vez lo que la empresa tecleó en el Excel; el resto de las hojas (TRE, GAL, DIF SEM, DIF PT,
        Prod. Mes…) el sistema lo calcula a partir de esto:</span></p>
      <ul class="kx-lista-carga">
        <li><b>Movimientos</b> · las 5 321 filas de la hoja (las 5 con peso 0 no se cargan).</li>
        <li><b>Inventario físico</b> · los kg «Físico» de <i>N Lev Fis</i> como conteo de SEM al 21-11-2026, en borrador: no ajusta saldos hasta que lo cierres.</li>
        <li><b>Consumo aplicado</b> · la columna «SISTEMA» de <i>CONS</i> por planta y producto (noviembre 2026).</li>
      </ul>
      <p style="margin-top:12px"><button type="button" class="btn btn--primario" id="im-excel">
        <i data-icono="arrow-down-to-line"></i> Cargar los datos del Excel</button>
        <small style="margin-left:8px;color:var(--texto-3)">Si algo ya estaba cargado, se omite: no se duplica.</small></p>
      <div class="kx-prueba">
        <b>Prueba con pocas filas</b>
        <span>Carga sólo las primeras filas de la hoja Movimientos para compararlas a mano con el Excel.</span>
        <label>Filas <input id="im-n" type="number" min="1" max="500" value="5"></label>
        <button type="button" class="btn btn--linea" id="im-primeras"><i data-icono="list-checks"></i> Cargar primeras filas</button>
      </div>
      <div id="im-excel-resultado"></div>
    </div>
    ${puede('GESTIONAR_USUARIOS') ? `
    <div class="tarjeta kx-pad kx-peligro" style="margin-top:18px">
      <h3 class="kx-sub-titulo">Empezar de cero</h3>
      <p>Borra <b>todos</b> los movimientos, certificados, importaciones, conteos, consumos, periodos, pesajes y producciones.
         Se conservan usuarios, productos, centros, máquinas y la auditoría. No se puede deshacer.</p>
      <button type="button" class="btn btn--peligro" id="im-cero"><i data-icono="trash-2"></i> Borrar todos los datos</button>
    </div>` : ''}
    <div class="tarjeta kx-pad" style="margin-top:18px">
      <h3 class="kx-sub-titulo">Importar la hoja «Movimientos» del KARDEX</h3>
      <p class="nota"><i data-icono="info"></i><span>
        En Excel abre la hoja <b>Movimientos</b> y usa «Guardar como → CSV UTF-8». Se leen las columnas
        Base, Origen, Bodega, Maq, Turn, Trans, Fecha, Peso (kg) y Cert.; las demás se ignoran.
        Primero verás el resumen y los errores por fila; nada se guarda hasta que confirmes.</span></p>
      <label class="kx-soltar" id="im-soltar" tabindex="0">
        <i data-icono="arrow-down-to-line"></i>
        <b>Arrastra aquí el archivo CSV o haz clic para elegirlo</b>
        <span id="im-nombre">Ningún archivo elegido</span>
        <input id="im-archivo" type="file" accept=".csv,text/csv,.txt" hidden>
      </label>
      <div id="im-resumen"></div>
    </div>
    <div class="tarjeta" style="margin-top:18px">
      <div class="kx-cabeza"><h3>Importaciones anteriores</h3></div>
      ${tabla([
        { titulo: 'Archivo', valor: i => i.archivo },
        { titulo: 'Filas', num: true, valor: i => miles(i.filas) },
        { titulo: 'Movimientos', num: true, valor: i => miles(i.movimientos) },
        { titulo: 'Importado por', valor: i => `${i.creadoPor} · ${fechaHora(i.creadoEn)}` },
        { titulo: 'Observaciones', clase: 'kx-texto', valor: i => i.observaciones || '' }
      ], historial, { vacioTexto: 'Todavía no se ha importado ningún archivo' })}
    </div>`;
  montarIconos(panel);

  $('#im-excel', panel).addEventListener('click', async ev => {
    const boton = ev.currentTarget;
    boton.disabled = true; boton.dataset.cargando = 'si';
    try {
      const r = await API.cargarExcelKardex();
      $('#im-excel-resultado', panel).innerHTML = `<ul class="kx-lista-carga kx-lista-carga--hecho">${r.pasos.map(p =>
        `<li><b>${esc(p.nombre)}</b> · ${p.estado === 'YA_CARGADO' ? 'ya estaba cargado' : 'cargado'} — ${esc(p.detalle)}</li>`).join('')}</ul>`;
      aviso('Datos del Excel en el sistema', 'Movimientos, inventario físico y consumo aplicado listos', 'ok');
      Estado.emitir('kardex');
      setTimeout(() => { if (ctx.vigente()) pintarImportar(panel, ctx).then(() => {
        const caja = $('#im-excel-resultado', panel);
        if (caja) caja.innerHTML = `<ul class="kx-lista-carga kx-lista-carga--hecho">${r.pasos.map(p =>
          `<li><b>${esc(p.nombre)}</b> · ${p.estado === 'YA_CARGADO' ? 'ya estaba cargado' : 'cargado'} — ${esc(p.detalle)}</li>`).join('')}</ul>`;
      }); }, 50);
    } catch (e) {
      aviso('No se cargaron los datos', e.message || 'Intenta de nuevo', 'error');
    } finally {
      boton.disabled = false; delete boton.dataset.cargando;
    }
  });

  const pintarPasos = r => {
    const caja = $('#im-excel-resultado', panel);
    if (caja) caja.innerHTML = `<ul class="kx-lista-carga kx-lista-carga--hecho">${r.pasos.map(p =>
      `<li><b>${esc(p.nombre)}</b> · ${p.estado === 'YA_CARGADO' ? 'ya estaba cargado' : 'cargado'} — ${esc(p.detalle)}</li>`).join('')}</ul>`;
  };
  $('#im-primeras', panel).addEventListener('click', async ev => {
    const boton = ev.currentTarget, n = Number(valor(panel, 'im-n')) || 5;
    boton.disabled = true;
    try {
      const r = await API.cargarPrimerasFilas(n);
      pintarPasos(r);
      aviso('Filas de prueba cargadas', `Ve a KARDEX para verlas (filas 2 a ${n + 1} del Excel)`, 'ok');
      Estado.emitir('kardex');
    } catch (e) { aviso('No se cargaron', e.message, 'error'); }
    finally { boton.disabled = false; }
  });
  $('#im-cero', panel)?.addEventListener('click', async () => {
    const texto = await pedirTexto({
      titulo: 'Borrar todos los datos', etiqueta: 'Escribe BORRAR para confirmar', aceptar: 'Borrar todo',
      texto: 'Se borran movimientos, certificados, importaciones, conteos, consumos, periodos, pesajes y producciones. No se puede deshacer.'
    });
    if (texto == null) return;
    if (texto.trim() !== 'BORRAR') return aviso('No se borró nada', 'Hay que escribir BORRAR en mayúsculas', 'error');
    try {
      const r = await API.empezarDeCero('BORRAR');
      const total = Object.values(r.borrados).reduce((a, b) => a + b, 0);
      aviso('Sistema en cero', `${miles(total)} registros borrados. Ya puedes cargar datos nuevos.`, 'ok');
      Estado.emitir('kardex');
      Estado.emitir('pesajes');
      Estado.emitir('producciones');
      pintarImportar(panel, ctx);
    } catch (e) { aviso('No se borró', e.message, 'error'); }
  });

  const zona = $('#im-soltar', panel), input = $('#im-archivo', panel);
  let archivo = null, contenido = null;

  const leer = async f => {
    if (!f) return;
    if (f.size > 20 * 1024 * 1024) return aviso('Archivo demasiado grande', 'El límite es 20 MB', 'error');
    archivo = f.name;
    const buf = await f.arrayBuffer();
    // Excel guarda «CSV UTF-8» o «CSV (delimitado por comas)» en Windows-1252: se prueban los dos.
    try { contenido = new TextDecoder('utf-8', { fatal: true }).decode(buf); }
    catch { contenido = new TextDecoder('windows-1252').decode(buf); }
    $('#im-nombre', panel).textContent = `${f.name} · ${miles(Math.round(f.size / 1024))} KB`;
    previsualizar();
  };
  input.addEventListener('change', () => leer(input.files[0]));
  zona.addEventListener('keydown', ev => { if (ev.key === 'Enter' || ev.key === ' ') { ev.preventDefault(); input.click(); } });
  zona.addEventListener('dragover', ev => { ev.preventDefault(); zona.dataset.sobre = 'si'; });
  zona.addEventListener('dragleave', () => { delete zona.dataset.sobre; });
  zona.addEventListener('drop', ev => { ev.preventDefault(); delete zona.dataset.sobre; leer(ev.dataTransfer.files[0]); });

  const resumenHtml = r => `
    <dl class="kx-cifras" style="margin-top:16px">
      <div><dt>Filas con datos</dt><dd>${miles(r.filasConDatos)}</dd></div>
      <div><dt>Válidas</dt><dd>${miles(r.validas)}</dd></div>
      <div class="${r.conError ? 'kx-alerta' : ''}"><dt>Con error</dt><dd>${miles(r.conError)}</dd></div>
      <div><dt>Certificados nuevos</dt><dd>${miles(r.certificadosNuevos)}<small>${miles(r.certificadosExistentes)} ya existían</small></dd></div>
      <div><dt>Fechas</dt><dd class="t">${fechaCorta(r.desde)} – ${fechaCorta(r.hasta)}</dd></div>
    </dl>
    ${tabla([
      { titulo: 'Tipo', valor: f => f.tipo },
      { titulo: 'Movimientos', num: true, valor: f => miles(f.n) },
      { titulo: 'kg', num: true, valor: f => kg(f.kg, 0) },
      { titulo: 't', num: true, valor: f => ton(f.kg) }
    ], Object.keys(r.porTipo).map(t => ({ tipo: t, n: r.porTipo[t], kg: r.kgPorTipo[t] })))}
    ${r.errores.length ? `<div class="kx-cabeza"><h3>Filas con error</h3><p>No se importan. Corrige el Excel o confirma importar sólo las válidas.</p></div>
      ${tabla([{ titulo: 'Fila', num: true, valor: e => e.fila }, { titulo: 'Motivo', clase: 'kx-texto', valor: e => e.mensaje }], r.errores)}` : ''}
    ${r.avisos.length ? `<div class="kx-cabeza"><h3>Avisos</h3></div>
      ${tabla([{ titulo: 'Fila', num: true, valor: e => e.fila }, { titulo: 'Aviso', clase: 'kx-texto', valor: e => e.mensaje }], r.avisos)}` : ''}
    ${notas(r.notas)}`;

  const previsualizar = async () => {
    const caja = $('#im-resumen', panel);
    caja.innerHTML = '<p class="kx-pad">Leyendo el archivo…</p>';
    let r;
    try { r = await API.previsualizarImportacion(archivo, contenido); }
    catch (e) { caja.innerHTML = ''; return aviso('No se pudo leer el archivo', e.message, 'error'); }
    caja.innerHTML = resumenHtml(r) + (r.validas ? `
      <div class="acciones" style="display:flex;gap:8px;justify-content:flex-end;margin-top:14px">
        <button class="btn btn--primario" id="im-confirmar"><i data-icono="save"></i>
          Importar ${miles(r.validas)} movimientos${r.conError ? ' (omitir errores)' : ''}</button>
      </div>` : '');
    montarIconos(caja);
    $('#im-confirmar', caja)?.addEventListener('click', async ev => {
      const boton = ev.currentTarget;
      const ok = await confirmar({ titulo: 'Importar al KARDEX',
        mensaje: `Se registrarán ${miles(r.validas)} movimientos y ${miles(r.certificadosNuevos)} certificados nuevos. El mismo archivo no se podrá volver a importar.`,
        textoAceptar: 'Importar', peligro: false });
      if (!ok) return;
      try {
        const fin = await conCarga(boton, () => API.importarKardex(archivo, contenido, r.conError > 0));
        aviso('KARDEX importado', `${miles(fin.validas)} movimientos`, 'ok');
        Estado.emitir('kardex');
        catalogoKardex(true);
        pintarImportar(panel, ctx);
      } catch (e) { aviso('No se importó', e.message, 'error'); }
    });
  };
}
