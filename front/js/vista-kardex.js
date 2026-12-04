/* ============================================================================
 *  INCASA · js/vista-kardex.js
 *  ---------------------------------------------------------------------------
 *  Reportes del KARDEX, calculados por el servidor sobre el libro:
 *    Diferencias por planta (DIF SEM / DIF PT) · Producción (Prod. Mes) ·
 *    Consumo aplicado y por aplicar (CONS) · Capa de zinc (CP ZN) ·
 *    Balance por bodega (Bal. Mat.) · Control de certificados (Repite/Dif/Num)
 *  ==========================================================================*/

import { API } from './api.js';
import { Estado } from './estado.js';
import { montarIconos } from './iconos.js';
import { $, esc, aviso, puede, hoyISO, miles, abrirModal } from './ui.js';
import {
  catalogoKardex, centrosDe, opcionesCentros, kg, ton, fechaCorta, etiquetaTipo, etiquetaEstadoCert, tabla,
  campoRango, inicioDeMes, valor, exportar, montarPestanas, cargando, falloCarga, notas, campoProducto,
  leerProducto, enlazarProducto, cabezaModal, pieModal, conCarga
} from './kardex-comun.js';
import { verCertificado, verMovimiento } from './kardex-modales.js';

export const VistaKardex = {
  raiz: null,
  pestanas: null,

  async montar(raiz) {
    this.raiz = raiz;
    cargando(raiz, 'Cargando reportes…');
    try { await catalogoKardex(); }
    catch (e) { return falloCarga(raiz, e, () => this.montar(raiz)); }
    this.pestanas = montarPestanas(raiz, {
      clave: 'kardex', rotulo: 'KARDEX · controles y reportes', titulo: 'Reportes del KARDEX', puede,
      pestanas: [
        { id: 'diferencias', texto: 'Diferencias por planta', icono: 'scale', pintar: pintarDiferencias },
        { id: 'produccion', texto: 'Producción', icono: 'factory', pintar: pintarProduccion },
        { id: 'consumos', texto: 'Consumo por aplicar', icono: 'clipboard-list', pintar: pintarConsumos },
        { id: 'zinc', texto: 'Capa de zinc', icono: 'layers', pintar: pintarZinc },
        { id: 'balance', texto: 'Balance', icono: 'sigma', pintar: pintarBalance },
        { id: 'control', texto: 'Control de certificados', icono: 'shield-check', pintar: pintarControl }
      ]
    });
    Estado.on('kardex', () => { if (this.raiz?.isConnected && !this.raiz.hidden) this.pestanas?.recargar(); });
  },

  alMostrar() { this.pestanas?.recargar(); }
};

/** Tarjeta estándar: filtros + cuerpo + notas, con su CSV. */
function marco(panel, { filtros, csv = true }) {
  panel.innerHTML = `
    <div class="tarjeta">
      <div class="filtros">${filtros}${csv ? '<button class="btn btn--linea" data-csv><i data-icono="file-down"></i> CSV</button>' : ''}</div>
      <div data-cuerpo><p class="kx-pad">Calculando…</p></div>
    </div>`;
  montarIconos(panel);
  return $('[data-cuerpo]', panel);
}

const firmado = (v, dec = 0) => `<span class="${v < -0.005 ? 'kx-neg' : v > 0.005 ? 'kx-pos' : ''}">${kg(v, dec)}</span>`;

/* ============================================================================
 *  DIFERENCIAS POR PLANTA
 * ==========================================================================*/

const COL_DIF = [
  { titulo: 'Planta', valor: f => f.planta, html: f => `<b>${esc(f.planta)}</b>` },
  { titulo: 'Recepción (A)', num: true, valor: f => kg(f.recepcion, 0), exportar: f => f.recepcion },
  { titulo: 'Devolución (B)', num: true, valor: f => kg(f.devolucion, 0), exportar: f => f.devolucion },
  { titulo: 'Desperdicio (C)', num: true, valor: f => kg(f.desperdicio, 0), exportar: f => f.desperdicio },
  { titulo: 'Real A−B−C', num: true, valor: f => kg(f.real, 0), exportar: f => f.real },
  { titulo: 'Informada', num: true, valor: f => kg(f.informada, 0), exportar: f => f.informada },
  { titulo: 'Diferencia', num: true, valor: f => kg(f.diferencia, 0), exportar: f => f.diferencia, html: f => firmado(f.diferencia) },
  { titulo: 'Merma %', num: true, valor: f => f.mermaPct == null ? '—' : f.mermaPct.toFixed(2) + ' %' },
  { titulo: 'Estado', valor: f => f.estado,
    html: f => `<span class="etiqueta etiqueta--${f.estado === 'EN CONTRA' ? 'error' : f.estado === 'A FAVOR' ? 'ok' : 'neutra'}">${esc(f.estado)}</span>` },
  { titulo: 'Informado hasta', valor: f => f.ultimaInformada ? fechaCorta(f.ultimaInformada) : '—',
    html: f => f.planta?.startsWith('Total') ? '' : `${f.ultimaInformada ? fechaCorta(f.ultimaInformada) : '—'}${f.informePendiente
      ? ' <span class="etiqueta etiqueta--ambar" title="Recibió material después de su último informe de producción">pendiente</span>' : ''}` }
];

export async function pintarDiferencias(panel, ctx) {
  const cuerpo = marco(panel, { filtros: campoRango('di', inicioDeMes(), hoyISO()) });
  let filas = [];
  const cargar = async () => {
    let r;
    try { r = await API.diferencias({ desde: valor(panel, 'di-desde'), hasta: valor(panel, 'di-hasta') }); }
    catch (e) { return falloCarga(cuerpo, e, cargar); }
    if (!ctx.vigente()) return;
    filas = r.filas;
    const grupo = (g, titulo, total) => {
      const fs = r.filas.filter(f => f.grupo === g);
      if (!fs.length) return '';
      return `<div class="kx-cabeza"><h3>${esc(titulo)}</h3></div>${tabla(COL_DIF, fs, { total })}`;
    };
    const solo = ctx.opciones?.grupo;   // DIF SEM → SEMIELABORADO · DIF PT → TERMINADO
    cuerpo.innerHTML = (!solo || solo === 'SEMIELABORADO' ? grupo('SEMIELABORADO', 'Plantas de semielaborado', r.totalSemielaborado) : '')
      + (!solo || solo === 'TERMINADO' ? grupo('TERMINADO', 'Plantas de producto terminado', r.totalTerminado) : '')
      + (r.filas.length ? '' : '<div class="vacio"><b>Sin movimientos de plantas en el periodo</b></div>')
      + notas(r.notas);
  };
  ['di-desde', 'di-hasta'].forEach(id => $('#' + id, panel).addEventListener('change', cargar));
  exportar($('[data-csv]', panel), `kardex-diferencias-${hoyISO()}.csv`, [{ titulo: 'Grupo', valor: f => f.grupo }, ...COL_DIF], () => filas);
  await cargar();
}

/* ============================================================================
 *  PRODUCCIÓN POR PLANTA, TURNO Y MÁQUINA
 * ==========================================================================*/

export async function pintarProduccion(panel, ctx) {
  const cuerpo = marco(panel, { filtros: campoRango('pr', inicioDeMes(), hoyISO()) });
  let detalle = [];
  const COL = [
    { titulo: 'Planta', valor: f => f.planta },
    { titulo: 'Turno', valor: f => f.turno === '—' ? 'Sin turno' : f.turno },
    { titulo: 'Máquina', valor: f => f.maquina || '—' },
    { titulo: 'Registros', num: true, valor: f => miles(f.registros), exportar: f => f.registros },
    { titulo: 'kg', num: true, valor: f => kg(f.kg, 0), exportar: f => f.kg },
    { titulo: 't', num: true, valor: f => ton(f.kg), exportar: f => f.toneladas }
  ];
  const cargar = async () => {
    let r;
    try { r = await API.produccionKardex({ desde: valor(panel, 'pr-desde'), hasta: valor(panel, 'pr-hasta') }); }
    catch (e) { return falloCarga(cuerpo, e, cargar); }
    if (!ctx.vigente()) return;
    detalle = r.detalle;
    const max = Math.max(1, ...r.porPlanta.map(p => p.kg));
    cuerpo.innerHTML = `
      <div class="kx-cabeza"><h3>Por planta</h3><p>Entradas de producción a bodega y producto terminado informado · total ${kg(r.totalKg, 0)} kg (${ton(r.totalKg)} t)</p></div>
      <div class="kx-pad">
        ${r.porPlanta.length ? r.porPlanta.map(p => `
          <div class="reparto__fila" style="display:grid;grid-template-columns:minmax(150px,220px) 1fr 140px;gap:10px;align-items:center;margin-bottom:8px">
            <span>${esc(p.planta)}</span>
            <span class="reparto__pista" style="height:10px;border-radius:6px;background:var(--superficie-tenue);overflow:hidden">
              <span style="display:block;height:100%;width:${(p.kg / max * 100).toFixed(1)}%;background:var(--accion)"></span></span>
            <span class="num" style="text-align:right;font-family:var(--dato)">${kg(p.kg, 0)} kg</span>
          </div>`).join('') : '<div class="vacio"><b>Sin producción en el periodo</b></div>'}
      </div>
      <div class="kx-cabeza"><h3>Detalle por turno y máquina</h3></div>
      ${tabla(COL, r.detalle)}`;
  };
  ['pr-desde', 'pr-hasta'].forEach(id => $('#' + id, panel).addEventListener('change', cargar));
  exportar($('[data-csv]', panel), `kardex-produccion-${hoyISO()}.csv`, COL, () => detalle);
  await cargar();
}

/* ============================================================================
 *  CONSUMO APLICADO Y POR APLICAR (CONS)
 * ==========================================================================*/

export async function pintarConsumos(panel, ctx) {
  const hoy = new Date(hoyISO() + 'T12:00:00');
  const cuerpo = marco(panel, { filtros: `
    <div class="campo"><label for="co-mes">Mes</label><input id="co-mes" type="month" value="${hoy.getFullYear()}-${String(hoy.getMonth() + 1).padStart(2, '0')}"></div>
    <div class="campo"><label for="co-planta">Planta</label><select id="co-planta">${opcionesCentros(centrosDe('PLANTA', 'CONSUMO', 'DESTINO'), '', 'Todas')}</select></div>` });
  let filas = [];
  const COL = [
    { titulo: 'Planta', valor: f => f.planta },
    { titulo: 'Código', valor: f => f.codigoContable || '' },
    { titulo: 'Producto', clase: 'kx-texto', valor: f => f.producto },
    { titulo: 'Salidas', num: true, valor: f => kg(f.salidas, 0), exportar: f => f.salidas },
    { titulo: 'Devoluciones', num: true, valor: f => kg(f.devoluciones, 0), exportar: f => f.devoluciones },
    { titulo: 'Consumo', num: true, valor: f => kg(f.neto, 0), exportar: f => f.neto },
    { titulo: 'Aplicado (sistema)', num: true, valor: f => f.aplicado == null ? '—' : kg(f.aplicado, 0), exportar: f => f.aplicado ?? '' },
    { titulo: 'Por aplicar', num: true, valor: f => kg(f.porAplicar, 0), exportar: f => f.porAplicar, html: f => `<b>${firmado(f.porAplicar)}</b>` },
    { titulo: '', valor: () => '', html: f => f.plantaId && puede('GESTIONAR_INVENTARIO')
        ? `<button type="button" class="btn-icono" data-aplicar="${f.plantaId}|${f.productoId}" title="Registrar lo aplicado" aria-label="Registrar lo aplicado"><i data-icono="pencil"></i></button>` : '' }
  ];
  const mes = () => valor(panel, 'co-mes').split('-').map(Number);
  const cargar = async () => {
    const [anio, m] = mes();
    if (!anio) return;
    let r;
    try { r = await API.consumos({ anio, mes: m, plantaId: valor(panel, 'co-planta') }); }
    catch (e) { return falloCarga(cuerpo, e, cargar); }
    if (!ctx.vigente()) return;
    filas = r.filas;
    cuerpo.innerHTML = `
      <dl class="kx-cifras" style="margin:0 18px 14px">
        <div><dt>Consumo del mes</dt><dd>${kg(r.totalNeto, 0)}<small>kg</small></dd></div>
        <div><dt>Aplicado en el sistema</dt><dd>${kg(r.totalAplicado, 0)}<small>kg</small></dd></div>
        <div class="${Math.abs(r.totalPorAplicar) > 0.5 ? 'kx-alerta' : ''}"><dt>Por aplicar</dt><dd>${kg(r.totalPorAplicar, 0)}<small>kg</small></dd></div>
      </dl>
      ${tabla(COL, r.filas, { total: { planta: 'Total', producto: '', salidas: r.filas.reduce((s, f) => s + f.salidas, 0),
        devoluciones: r.filas.reduce((s, f) => s + f.devoluciones, 0), neto: r.totalNeto, aplicado: r.totalAplicado, porAplicar: r.totalPorAplicar } })}
      ${notas(r.notas)}`;
    montarIconos(cuerpo);
  };
  cuerpo.addEventListener('click', ev => {
    const b = ev.target.closest('[data-aplicar]');
    if (!b) return;
    const [plantaId, productoId] = b.dataset.aplicar.split('|').map(Number);
    const f = filas.find(x => x.plantaId === plantaId && x.productoId === productoId);
    modalAplicado(mes(), f, cargar);
  });
  ['co-mes', 'co-planta'].forEach(id => $('#' + id, panel).addEventListener('change', cargar));
  exportar($('[data-csv]', panel), `kardex-consumos-${valor(panel, 'co-mes')}.csv`, COL.slice(0, -1), () => filas);
  await cargar();
}

export function modalAplicado([anio, mes], fila, alGuardar) {
  abrirModal({
    ancho: 'angosto',
    html: `
      ${cabezaModal({ sello: 'info', icono: 'clipboard-list', titulo: 'Consumo aplicado en el sistema',
                      texto: fila ? `${fila.planta} · ${fila.producto}` : 'Registro mensual' })}
      <form novalidate>
        <div class="modal__cuerpo kx-modal">
          ${fila ? `<p class="nota"><i data-icono="info"></i><span>Consumo del KARDEX en ${String(mes).padStart(2, '0')}/${anio}: <b>${kg(fila.neto)} kg</b></span></p>` : `
            <div class="rejilla rejilla--1">
              <div class="campo"><label for="ap-planta">Planta</label><select id="ap-planta" required>${opcionesCentros(centrosDe('PLANTA', 'CONSUMO', 'DESTINO'))}</select></div>
              ${campoProducto({ id: 'ap-producto' })}
            </div>`}
          <div class="rejilla rejilla--2">
            <div class="campo"><label for="ap-kg">kg aplicados <span class="obligatorio">*</span></label>
              <input id="ap-kg" type="number" min="0" step="0.01" required value="${fila?.aplicado ?? fila?.neto ?? ''}"></div>
            <div class="campo"><label for="ap-doc">Documento</label><input id="ap-doc" type="text" maxlength="40" value="${esc(fila?.documento || '')}"></div>
          </div>
        </div>
        ${pieModal('Guardar', 'save')}
      </form>`,
    alMontar(caja, cerrar) {
      if (!fila) enlazarProducto($('#ap-producto', caja));
      $('form', caja).addEventListener('submit', async ev => {
        ev.preventDefault();
        const datos = {
          anio, mes,
          areaId: fila ? fila.plantaId : Number(valor(caja, 'ap-planta')) || null,
          productoId: fila ? fila.productoId : leerProducto($('#ap-producto', caja))?.id ?? null,
          kgAplicado: Number(valor(caja, 'ap-kg')),
          documento: valor(caja, 'ap-doc') || null
        };
        try {
          await conCarga($('button[type="submit"]', caja), () => API.fijarConsumoAplicado(datos));
          aviso('Consumo aplicado registrado', `${kg(datos.kgAplicado)} kg`, 'ok');
          cerrar();
          alGuardar?.();
        } catch (e) { aviso('No se guardó', e.message, 'error'); }
      });
    }
  });
}

/* ============================================================================
 *  CAPA DE ZINC
 * ==========================================================================*/

export async function pintarZinc(panel, ctx) {
  const cuerpo = marco(panel, { filtros: campoRango('zn', inicioDeMes(), hoyISO()) });
  let filas = [];
  const COL = [
    { titulo: 'Calibre', valor: f => f.calibre, html: f => `<b>${esc(f.calibre)}</b>` },
    { titulo: 'Recibido', num: true, valor: f => kg(f.recibido, 0), exportar: f => f.recibido },
    { titulo: 'Devuelto', num: true, valor: f => kg(f.devuelto, 0), exportar: f => f.devuelto },
    { titulo: 'Disponible', num: true, valor: f => kg(f.disponible, 0), exportar: f => f.disponible },
    { titulo: 'Galvanizado', num: true, valor: f => kg(f.producido, 0), exportar: f => f.producido },
    { titulo: 'Capa real (kg)', num: true, valor: f => kg(f.capaReal, 0), exportar: f => f.capaReal, html: f => firmado(f.capaReal) },
    { titulo: 'kg Zn / t', num: true, valor: f => f.kgPorTonelada == null ? '—' : kg(f.kgPorTonelada, 1), exportar: f => f.kgPorTonelada ?? '' },
    { titulo: 'Teórica (kg)', num: true, valor: f => kg(f.capaTeorica, 0), exportar: f => f.capaTeorica },
    { titulo: 'Real − teórica', num: true, valor: f => kg(f.realMenosTeorica, 0), exportar: f => f.realMenosTeorica, html: f => firmado(f.realMenosTeorica) }
  ];
  const cargar = async () => {
    let r;
    try { r = await API.zinc({ desde: valor(panel, 'zn-desde'), hasta: valor(panel, 'zn-hasta') }); }
    catch (e) { return falloCarga(cuerpo, e, cargar); }
    if (!ctx.vigente()) return;
    filas = r.filas;
    cuerpo.innerHTML = `
      <dl class="kx-cifras" style="margin:0 18px 14px">
        <div><dt>Planta</dt><dd class="t">${esc(r.planta)}</dd></div>
        <div><dt>Capa real</dt><dd>${kg(r.total.capaReal, 0)}<small>kg</small></dd></div>
        <div><dt>kg de zinc por tonelada</dt><dd>${r.total.kgPorTonelada == null ? '—' : kg(r.total.kgPorTonelada, 1)}</dd></div>
        <div><dt>Teórico</dt><dd>${kg(r.teoricoKgPorTonelada, 1)}<small>kg/t</small></dd></div>
      </dl>
      ${tabla(COL, r.filas, { total: r.total })}
      ${notas(r.notas)}`;
  };
  ['zn-desde', 'zn-hasta'].forEach(id => $('#' + id, panel).addEventListener('change', cargar));
  exportar($('[data-csv]', panel), `kardex-zinc-${hoyISO()}.csv`, COL, () => filas);
  await cargar();
}

/* ============================================================================
 *  BALANCE POR BODEGA
 * ==========================================================================*/

export async function pintarBalance(panel, ctx) {
  const cuerpo = marco(panel, { filtros: campoRango('ba', inicioDeMes(), hoyISO()) });
  let filas = [];
  const det = mapa => Object.entries(mapa || {}).map(([t, v]) => `${etiquetaTipo(t)} ${kg(v, 0)}`).join(' ') || '—';
  const COL = [
    { titulo: 'Bodega', valor: f => f.area, html: f => `<b>${esc(f.area)}</b>` },
    { titulo: 'Saldo inicial', num: true, valor: f => kg(f.saldoInicial, 0), exportar: f => f.saldoInicial },
    { titulo: 'Entradas', num: true, valor: f => kg(f.entradas, 0), exportar: f => f.entradas },
    { titulo: 'Detalle entradas', clase: 'kx-texto', valor: f => JSON.stringify(f.entradasPorTipo || {}), html: f => det(f.entradasPorTipo) },
    { titulo: 'Salidas', num: true, valor: f => kg(f.salidas, 0), exportar: f => f.salidas },
    { titulo: 'Detalle salidas', clase: 'kx-texto', valor: f => JSON.stringify(f.salidasPorTipo || {}), html: f => det(f.salidasPorTipo) },
    { titulo: 'Saldo final', num: true, valor: f => kg(f.saldoFinal, 0), exportar: f => f.saldoFinal, html: f => `<b>${kg(f.saldoFinal, 0)}</b>` }
  ];
  const cargar = async () => {
    let r;
    try { r = await API.balance({ desde: valor(panel, 'ba-desde'), hasta: valor(panel, 'ba-hasta') }); }
    catch (e) { return falloCarga(cuerpo, e, cargar); }
    if (!ctx.vigente()) return;
    filas = r.bodegas;
    cuerpo.innerHTML = `
      <dl class="kx-cifras" style="margin:0 18px 14px">
        <div><dt>Inventario inicial</dt><dd>${kg(r.saldoInicial, 0)}<small>kg</small></dd></div>
        <div><dt>Materia prima recibida</dt><dd>${kg(r.materiaPrimaRecibida, 0)}<small>kg</small></dd></div>
        <div><dt>Producción informada</dt><dd>${kg(r.produccionInformada, 0)}<small>kg</small></dd></div>
        <div><dt>Desperdicio</dt><dd>${kg(r.desperdicio, 0)}<small>kg</small></dd></div>
        <div><dt>Ventas y despachos</dt><dd>${kg(r.ventasYDespachos, 0)}<small>kg</small></dd></div>
        <div><dt>Inventario final</dt><dd>${kg(r.saldoFinal, 0)}<small>kg</small></dd></div>
      </dl>
      ${tabla(COL, r.bodegas)}
      ${notas(r.notas)}`;
  };
  ['ba-desde', 'ba-hasta'].forEach(id => $('#' + id, panel).addEventListener('change', cargar));
  exportar($('[data-csv]', panel), `kardex-balance-${hoyISO()}.csv`, COL, () => filas);
  await cargar();
}

/* ============================================================================
 *  CONTROL DE CERTIFICADOS
 * ==========================================================================*/

export async function pintarControl(panel, ctx) {
  const cuerpo = marco(panel, { filtros: campoRango('cc', inicioDeMes(), hoyISO()) });
  let observados = [];
  const COL = [
    { titulo: 'Certificado', valor: f => f.numero, html: f => `<button type="button" class="btn btn--fantasma btn--sm" data-cert="${esc(f.numero)}">${esc(f.numero)}</button>` },
    { titulo: 'Producto', clase: 'kx-texto', valor: f => f.producto },
    { titulo: 'Movs.', num: true, valor: f => f.movimientos },
    { titulo: 'kg entrada', num: true, valor: f => kg(f.kgEntrada, 0), exportar: f => f.kgEntrada },
    { titulo: 'kg salida', num: true, valor: f => kg(f.kgSalida, 0), exportar: f => f.kgSalida },
    { titulo: 'Dif. kg', num: true, valor: f => kg(f.diferenciaKg, 0), exportar: f => f.diferenciaKg, html: f => firmado(f.diferenciaKg) },
    { titulo: 'Observación', clase: 'kx-texto', valor: f => [
        Math.abs(f.diferenciaKg) > 0.005 && 'peso distinto',
        f.productoDistinto && 'producto distinto',
        f.salidaAntesDeEntrada && 'salida con fecha anterior a la entrada',
        f.movimientos > 2 && 'más de dos movimientos'].filter(Boolean).join(' · ') },
    { titulo: 'Estado', valor: f => f.estado, html: f => etiquetaEstadoCert(f.estado) }
  ];
  const cargar = async () => {
    let r;
    try { r = await API.controlCertificados({ desde: valor(panel, 'cc-desde'), hasta: valor(panel, 'cc-hasta') }); }
    catch (e) { return falloCarga(cuerpo, e, cargar); }
    if (!ctx.vigente()) return;
    observados = r.observados;
    cuerpo.innerHTML = `
      <dl class="kx-cifras" style="margin:0 18px 14px">
        <div><dt>Certificados con movimiento</dt><dd>${miles(r.certificados)}</dd></div>
        <div><dt>Pares entrada / salida</dt><dd>${miles(r.pares)}</dd></div>
        <div><dt>Bobinas en bodega</dt><dd>${miles(r.abiertos)}<small>${kg(r.kgAbiertos, 0)} kg</small></dd></div>
        <div class="${r.conObservaciones ? 'kx-alerta' : ''}"><dt>Con observaciones</dt><dd>${miles(r.conObservaciones)}</dd></div>
        <div class="${r.movimientosSinCertificado ? 'kx-alerta' : ''}"><dt>Movimientos sin certificado</dt><dd>${miles(r.movimientosSinCertificado)}<small>${kg(r.kgSinCertificado, 0)} kg</small></dd></div>
      </dl>
      <div class="kx-cabeza"><h3>Certificados con observaciones</h3><p>Un par entrada/salida debe tener el mismo peso y producto, y la salida no puede ser anterior a la entrada.</p></div>
      ${tabla(COL, r.observados, { vacioTexto: 'Todos los certificados del periodo están en regla' })}
      <div class="kx-cabeza"><h3>Movimientos de bobina sin certificado</h3><p>Entradas, salidas y devoluciones registradas sin número de certificado.</p></div>
      ${tabla([
        { titulo: 'Fecha', valor: m => fechaCorta(m.fecha) },
        { titulo: 'Tipo', valor: m => m.tipo, html: m => etiquetaTipo(m.tipo) },
        { titulo: 'Producto', clase: 'kx-texto', valor: m => m.producto },
        { titulo: 'Origen', valor: m => m.origen || '—' },
        { titulo: 'Destino', valor: m => m.destino || '—' },
        { titulo: 'kg', num: true, valor: m => kg(m.pesoKg) }
      ], r.sinCertificado.map(m => ({ ...m, __attrs: `data-clic data-mov="${m.id}"` })), { vacioTexto: 'Ninguno' })}`;
    montarIconos(cuerpo);
    cuerpo.onclick = ev => {
      const c = ev.target.closest('[data-cert]');
      if (c) return verCertificado(c.dataset.cert);
      const f = ev.target.closest('tr[data-mov]');
      if (f) verMovimiento(r.sinCertificado.find(m => String(m.id) === f.dataset.mov));
    };
  };
  ['cc-desde', 'cc-hasta'].forEach(id => $('#' + id, panel).addEventListener('change', cargar));
  exportar($('[data-csv]', panel), `kardex-control-certificados-${hoyISO()}.csv`, COL, () => observados);
  await cargar();
}

