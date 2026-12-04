/* ============================================================================
 *  INCASA · js/vista-inventario.js
 *  ---------------------------------------------------------------------------
 *  Inventario del KARDEX:
 *    Existencias ........ saldo por producto y bodega a una fecha de corte
 *    Bobinas ............ certificados: dónde está cada bobina
 *    Kardex por bodega .. lo que eran las hojas ALA, TRE, GAL, ROL-REC…
 *    Kardex de producto . detalle cronológico con saldo corrido
 *  ==========================================================================*/

import { API } from './api.js';
import { Estado } from './estado.js';
import { montarIconos } from './iconos.js';
import { $, esc, aviso, puede, hoyISO, miles, descargarCSV } from './ui.js';
import {
  catalogoKardex, centrosDe, opcionesCentros, opcionesBodegas, idSem, producto, campoProducto,
  enlazarProducto, leerProducto, kg, ton, fechaCorta, etiquetaTipo, etiquetaEstadoCert, ESTADOS_CERT, tabla,
  campoRango, inicioDeMes, valor, exportar, montarPestanas, cargando, falloCarga, notas
, etapa, etiquetaEtapa
} from './kardex-comun.js';
import { verCertificado, verMovimiento } from './kardex-modales.js';

export const VistaInventario = {
  raiz: null,
  pestanas: null,

  async montar(raiz) {
    this.raiz = raiz;
    cargando(raiz, 'Cargando el inventario…');
    try { await catalogoKardex(); }
    catch (e) { return falloCarga(raiz, e, () => this.montar(raiz)); }
    this.pestanas = montarPestanas(raiz, {
      clave: 'inventario', rotulo: 'KARDEX · existencias y trazabilidad', titulo: 'Inventario', puede,
      pestanas: [
        { id: 'existencias', texto: 'Existencias', icono: 'warehouse', pintar: (p, c) => pintarExistencias(p, c) },
        { id: 'bobinas', texto: 'Bobinas y certificados', icono: 'file-check', pintar: (p, c) => pintarBobinas(p, c) },
        { id: 'bodega', texto: 'Kardex por bodega', icono: 'layers', pintar: (p, c) => pintarKardexBodega(p, c) },
        { id: 'producto', texto: 'Kardex de producto', icono: 'list-checks', pintar: (p, c) => pintarKardexProducto(p, c) }
      ]
    });
    Estado.on('kardex', () => { if (this.raiz?.isConnected && !this.raiz.hidden) this.pestanas?.recargar(); });
  },

  alMostrar() { this.pestanas?.recargar(); },

  verProducto(productoId, bodegaId) {
    this.pestanas.activar('producto', false, { productoId, bodegaId });
  }
};

const familias = () => centrosDe('PLANTA', 'ORIGEN');

/* ============================================================================
 *  EXISTENCIAS
 * ==========================================================================*/

const COL_EXIST = [
  { titulo: 'Bodega', valor: f => f.area },
  { titulo: 'Código', valor: f => f.codigoContable || '' },
  { titulo: 'Etapa', valor: f => etapa(f.codigoContable)?.nombre || '', html: f => etiquetaEtapa(f.codigoContable) },
  { titulo: 'Producto', clase: 'kx-texto', valor: f => f.producto,
    html: f => `${esc(f.producto)}<span class="kx-sub">${esc(f.idKardex || '')}${f.familia ? ' · ' + esc(f.familia) : ''}</span>` },
  { titulo: 'kg', num: true, valor: f => kg(f.kg), exportar: f => f.kg },
  { titulo: 'Bobinas', num: true, valor: f => f.certificados ? miles(f.certificados) : '—', exportar: f => f.certificados },
  { titulo: 'kg en bobinas', num: true, valor: f => f.certificados ? kg(f.kgCertificados) : '—', exportar: f => f.kgCertificados },
  { titulo: 'kg sin certificado', num: true, valor: f => kg(f.kgSinCertificado),
    html: f => Math.abs(f.kgSinCertificado) > 0.005 ? `<span class="${f.kgSinCertificado < 0 ? 'kx-neg' : ''}">${kg(f.kgSinCertificado)}</span>` : '—',
    exportar: f => f.kgSinCertificado },
  { titulo: 'Unidades', num: true, valor: f => f.unidades != null ? `${kg(f.unidades)} ${f.unidad || ''}` : '—' }
];

export async function pintarExistencias(panel, ctx) {
  panel.innerHTML = `
    <div class="tarjeta">
      <div class="filtros">
        <div class="campo"><label for="ex-fecha">Fecha de corte</label><input id="ex-fecha" type="date" value="${hoyISO()}" max="${hoyISO()}"></div>
        <div class="campo"><label for="ex-bodega">Bodega</label><select id="ex-bodega"><option value="">Todas</option>${opcionesBodegas(idSem())}</select></div>
        <div class="campo"><label for="ex-familia">Familia</label><select id="ex-familia">${opcionesCentros(familias(), '', 'Todas')}</select></div>
        <div class="campo"><label for="ex-tipo">Tipo de producto</label>
          <select id="ex-tipo"><option value="">Todos</option>${(await catalogoKardex()).tiposProducto.map(t => `<option value="${t.codigo}">${t.codigo} · ${esc(t.nombre)}</option>`).join('')}</select></div>
        <button class="btn btn--linea" id="ex-csv"><i data-icono="file-down"></i> CSV</button>
      </div>
      <dl class="kx-cifras kx-pad" id="ex-cifras" style="margin:0 18px 0"></dl>
      <div id="ex-tabla"></div>
    </div>`;
  montarIconos(panel);
  let datos = [];
  const cargar = async () => {
    $('#ex-tabla', panel).innerHTML = '<p class="kx-pad">Calculando…</p>';
    let r;
    try {
      r = await API.existencias({ fecha: valor(panel, 'ex-fecha'), bodegaId: valor(panel, 'ex-bodega'),
                                  familiaId: valor(panel, 'ex-familia'), tipoProducto: valor(panel, 'ex-tipo') });
    } catch (e) { return falloCarga($('#ex-tabla', panel), e, cargar); }
    if (!ctx.vigente()) return;
    datos = r.filas;
    const sinCert = r.filas.reduce((s, f) => s + f.kgSinCertificado, 0);
    $('#ex-cifras', panel).innerHTML = `
      <div><dt>Existencia</dt><dd>${kg(r.totalKg, 0)}<small>kg</small></dd></div>
      <div><dt>Toneladas</dt><dd>${ton(r.totalKg)}<small>t</small></dd></div>
      <div><dt>Bobinas con certificado</dt><dd>${miles(r.totalCertificados)}</dd></div>
      <div><dt>Productos con saldo</dt><dd>${miles(r.filas.length)}</dd></div>
      <div class="${Math.abs(sinCert) > 0.5 ? 'kx-alerta' : ''}"><dt>Sin certificado</dt><dd>${kg(sinCert, 0)}<small>kg</small></dd></div>`;
    $('#ex-tabla', panel).innerHTML = tabla(COL_EXIST,
      r.filas.map(f => ({ ...f, __attrs: `data-clic data-producto="${f.productoId}" data-area="${f.areaId}"` })),
      { vacioTexto: 'Sin existencias con estos filtros',
        total: { area: 'Total', producto: '', kg: r.totalKg, certificados: r.totalCertificados,
                 kgCertificados: r.filas.reduce((s, f) => s + f.kgCertificados, 0), kgSinCertificado: sinCert } });
  };
  ['ex-fecha', 'ex-bodega', 'ex-familia', 'ex-tipo'].forEach(id => $('#' + id, panel).addEventListener('change', cargar));
  $('#ex-tabla', panel).addEventListener('click', ev => {
    const f = ev.target.closest('tr[data-producto]');
    if (f) (ctx.alProducto || ((a, b) => VistaInventario.verProducto(a, b)))(Number(f.dataset.producto), Number(f.dataset.area));
  });
  exportar($('#ex-csv', panel), `kardex-existencias-${hoyISO()}.csv`, COL_EXIST, () => datos);
  await cargar();
}

/* ============================================================================
 *  BOBINAS Y CERTIFICADOS
 * ==========================================================================*/

const COL_BOBINAS = [
  { titulo: 'Certificado', valor: c => c.numero, html: c => `<b class="num">${esc(c.numero)}</b>` },
  { titulo: 'Producto', clase: 'kx-texto', valor: c => c.producto,
    html: c => `${esc(c.producto)}<span class="kx-sub">${esc(c.codigoContable || '')}</span>` },
  { titulo: 'kg', num: true, valor: c => kg(c.pesoKg), exportar: c => c.pesoKg },
  { titulo: 'Fecha', valor: c => fechaCorta(c.fecha) },
  { titulo: 'Emitido por', valor: c => c.areaEmisora || '—' },
  { titulo: 'Estado', valor: c => ESTADOS_CERT[c.estado]?.texto || c.estado, html: c => etiquetaEstadoCert(c.estado) },
  { titulo: 'Ubicación', valor: c => c.areaActual || '—' },
  { titulo: 'Registro', valor: c => c.registro === 'IMPORTACION' ? 'Importado' : 'Manual' }
];

export async function pintarBobinas(panel, ctx) {
  panel.innerHTML = `
    <div class="tarjeta">
      <div class="filtros">
        <div class="campo" style="flex:2 1 220px">
          <label for="bo-buscar">Número o producto</label>
          <div class="campo__control"><i data-icono="search"></i><input id="bo-buscar" type="search" placeholder="290733, TRE14, Calibre 14…"></div>
        </div>
        <div class="campo"><label for="bo-estado">Estado</label>
          <select id="bo-estado"><option value="">Vigentes</option>${Object.entries(ESTADOS_CERT).map(([k, v]) => `<option value="${k}" ${k === 'EN_BODEGA' ? 'selected' : ''}>${esc(v.texto)}</option>`).join('')}</select></div>
        <div class="campo"><label for="bo-area">Ubicación</label><select id="bo-area">${opcionesCentros(centrosDe(), '', 'Cualquiera')}</select></div>
        ${campoRango('bo', '', '')}
        <button class="btn btn--linea" id="bo-csv"><i data-icono="file-down"></i> CSV</button>
      </div>
      <div id="bo-tabla"></div>
      <div class="pie-tabla"><span id="bo-conteo">—</span>
        <span class="acciones"><button class="btn btn--fantasma btn--sm" id="bo-mas">Ver 200 más</button></span></div>
    </div>`;
  montarIconos(panel);
  let datos = [], porPagina = 200;
  const cargar = async () => {
    let r;
    try {
      r = await API.certificados({ buscar: valor(panel, 'bo-buscar'), estado: valor(panel, 'bo-estado'),
        areaId: valor(panel, 'bo-area'), desde: valor(panel, 'bo-desde'), hasta: valor(panel, 'bo-hasta'), porPagina });
    } catch (e) { return aviso('No se cargaron los certificados', e.message, 'error'); }
    if (!ctx.vigente()) return;
    datos = r.datos;
    $('#bo-tabla', panel).innerHTML = tabla(COL_BOBINAS, r.datos.map(c => ({ ...c, __attrs: `data-clic data-id="${c.id}"` })),
      { vacioTexto: 'Ninguna bobina con estos filtros' });
    $('#bo-conteo', panel).textContent = `${miles(r.datos.length)} de ${miles(r.meta.total)} certificados · ${kg(r.meta.kg, 0)} kg certificados`;
    $('#bo-mas', panel).hidden = r.datos.length >= r.meta.total;
  };
  let espera;
  $('#bo-buscar', panel).addEventListener('input', () => { clearTimeout(espera); espera = setTimeout(cargar, 350); });
  ['bo-estado', 'bo-area', 'bo-desde', 'bo-hasta'].forEach(id => $('#' + id, panel).addEventListener('change', () => { porPagina = 200; cargar(); }));
  $('#bo-mas', panel).addEventListener('click', () => { porPagina = Math.min(500, porPagina + 200); cargar(); });
  $('#bo-tabla', panel).addEventListener('click', ev => {
    const f = ev.target.closest('tr[data-id]');
    if (f) verCertificado(f.dataset.id, { porId: true });
  });
  exportar($('#bo-csv', panel), `kardex-bobinas-${hoyISO()}.csv`, COL_BOBINAS, () => datos);
  await cargar();
}

/* ============================================================================
 *  KARDEX POR BODEGA (hojas TRE, GAL, ALA…)
 * ==========================================================================*/

export async function pintarKardexBodega(panel, ctx) {
  panel.innerHTML = `
    <div class="tarjeta">
      <div class="filtros">
        <div class="campo" ${ctx.opciones?.seccion ? 'style="display:none"' : ''}><label for="kb-bodega">Bodega</label><select id="kb-bodega">${opcionesBodegas(idSem())}</select></div>
        <div class="campo" ${ctx.opciones?.seccion ? 'style="display:none"' : ''}><label for="kb-familia">Familia</label><select id="kb-familia">${opcionesCentros(familias(), '', 'Todas')}</select></div>
        ${campoRango('kb', inicioDeMes(), hoyISO())}
        <div class="campo"><label for="kb-todos">Productos</label>
          <select id="kb-todos"><option value="">Con saldo o movimiento</option><option value="true">Todos</option></select></div>
        <button class="btn btn--linea" id="kb-csv"><i data-icono="file-down"></i> CSV</button>
      </div>
      <div id="kb-tabla"></div>
      ${notas([
        'Saldo final = saldo inicial + producción + devoluciones + otras entradas − salidas − otras salidas.',
        'El saldo inicial se acumula con todos los movimientos anteriores a «Desde» (no sólo las filas de saldo inicial).',
        'La producción sin turno (p. ej. galvanizado importado) se muestra aparte; en el Excel no se sumaba.'
      ])}
    </div>`;
  montarIconos(panel);
  let columnas = [], filas = [];
  const cargar = async () => {
    $('#kb-tabla', panel).innerHTML = '<p class="kx-pad">Calculando…</p>';
    let r;
    try {
      r = await API.kardexBodega({ bodegaId: valor(panel, 'kb-bodega'), familiaId: valor(panel, 'kb-familia'),
        desde: valor(panel, 'kb-desde'), hasta: valor(panel, 'kb-hasta'), todos: valor(panel, 'kb-todos'),
        seccion: ctx.opciones?.seccion || '' });
    } catch (e) { return falloCarga($('#kb-tabla', panel), e, cargar); }
    if (!ctx.vigente()) return;
    const n = v => v ? kg(v, 0) : '—';
    columnas = [
      { titulo: 'Código', valor: f => f.codigoContable || '' },
      { titulo: 'Producto', clase: 'kx-texto', valor: f => f.producto },
      { titulo: 'Saldo inicial', num: true, valor: f => n(f.saldoInicial), exportar: f => f.saldoInicial },
      ...r.turnos.map(t => ({ titulo: `Prod. ${t.titulo}`, num: true, valor: f => n(f.produccion[t.clave]), exportar: f => f.produccion[t.clave] || 0 })),
      { titulo: 'Total producción', num: true, valor: f => n(f.totalProduccion), exportar: f => f.totalProduccion },
      ...r.devoluciones.map(c => ({ titulo: `Dev. ${c.titulo}`, num: true, valor: f => n(f.devoluciones[c.clave]), exportar: f => f.devoluciones[c.clave] || 0 })),
      { titulo: 'Otras entradas', num: true, valor: f => n(f.otrasEntradas), exportar: f => f.otrasEntradas },
      ...r.salidas.map(c => ({ titulo: `Sal. ${c.titulo}`, num: true, valor: f => n(f.salidas[c.clave]), exportar: f => f.salidas[c.clave] || 0 })),
      { titulo: 'Otras salidas', num: true, valor: f => n(f.otrasSalidas), exportar: f => f.otrasSalidas },
      { titulo: 'Total salidas', num: true, valor: f => n(f.totalSalidas), exportar: f => f.totalSalidas },
      { titulo: 'Saldo final', num: true, valor: f => kg(f.saldoFinal, 0), exportar: f => f.saldoFinal,
        html: f => `<b class="${f.saldoFinal < -0.005 ? 'kx-neg' : ''}">${kg(f.saldoFinal, 0)}</b>` }
    ];
    filas = r.filas;
    $('#kb-tabla', panel).innerHTML = tabla(columnas,
      r.filas.map(f => ({ ...f, __attrs: `data-clic data-producto="${f.productoId}"` })),
      { total: r.total, vacioTexto: 'Sin movimientos en el periodo', clase: 'kx-kardex' });
  };
  ['kb-bodega', 'kb-familia', 'kb-desde', 'kb-hasta', 'kb-todos'].forEach(id => $('#' + id, panel).addEventListener('change', cargar));
  $('#kb-tabla', panel).addEventListener('click', ev => {
    const f = ev.target.closest('tr[data-producto]');
    if (f) (ctx.alProducto || ((a, b) => VistaInventario.verProducto(a, b)))(Number(f.dataset.producto), Number(valor(panel, 'kb-bodega')));
  });
  $('#kb-csv', panel).addEventListener('click', () => {
    if (!filas.length) return;
    descargarCSV(filas, columnas.map(c => ({ titulo: c.titulo, valor: c.exportar || c.valor })), `kardex-bodega-${hoyISO()}.csv`);
  });
  if (ctx.opciones?.familiaId) $('#kb-familia', panel).value = String(ctx.opciones.familiaId);
  await cargar();
}

/* ============================================================================
 *  KARDEX DE UN PRODUCTO
 * ==========================================================================*/

export async function pintarKardexProducto(panel, ctx) {
  const op = ctx.opciones || {};
  panel.innerHTML = `
    <div class="tarjeta">
      <div class="filtros">
        <div style="flex:3 1 340px">${campoProducto({ id: 'kp-producto', elegido: op.productoId })}</div>
        <div class="campo"><label for="kp-bodega">Bodega</label><select id="kp-bodega">${opcionesBodegas(op.bodegaId || idSem())}</select></div>
        ${campoRango('kp', inicioDeMes(), hoyISO())}
        <button class="btn btn--linea" id="kp-csv"><i data-icono="file-down"></i> CSV</button>
      </div>
      <dl class="kx-cifras" id="kp-cifras" style="margin:0 18px 14px"></dl>
      <div id="kp-tabla">${!op.productoId ? '<div class="vacio"><b>Elige un producto</b><p>Escribe su Id KARDEX (TRE14), su código contable o parte de la descripción.</p></div>' : ''}</div>
    </div>`;
  montarIconos(panel);
  let lineas = [];
  const COL = [
    { titulo: 'Fecha', valor: l => fechaCorta(l.fecha) },
    { titulo: 'Tipo', valor: l => l.tipo, html: l => etiquetaTipo(l.tipo) },
    { titulo: 'Origen', valor: l => l.origen || '—' },
    { titulo: 'Destino', valor: l => l.destino || '—' },
    { titulo: 'Certificado', valor: l => l.certificado || '',
      html: l => l.certificado ? `<button type="button" class="btn btn--fantasma btn--sm" data-cert="${esc(l.certificado)}">${esc(l.certificado)}</button>` : '—' },
    { titulo: 'Turno', valor: l => l.turno || '' },
    { titulo: 'Entrada', num: true, valor: l => l.entrada ? kg(l.entrada) : '', exportar: l => l.entrada },
    { titulo: 'Salida', num: true, valor: l => l.salida ? kg(l.salida) : '', exportar: l => l.salida },
    { titulo: 'Saldo', num: true, valor: l => kg(l.saldo), exportar: l => l.saldo, html: l => `<b>${kg(l.saldo)}</b>` }
  ];
  const cargar = async () => {
    const p = leerProducto($('#kp-producto', panel));
    if (!p) return;
    let r;
    try { r = await API.kardexProducto(p.id, { bodegaId: valor(panel, 'kp-bodega'), desde: valor(panel, 'kp-desde'), hasta: valor(panel, 'kp-hasta') }); }
    catch (e) { return falloCarga($('#kp-tabla', panel), e, cargar); }
    if (!ctx.vigente()) return;
    lineas = r.lineas;
    $('#kp-cifras', panel).innerHTML = `
      <div><dt>Saldo inicial</dt><dd>${kg(r.saldoInicial)}<small>kg</small></dd></div>
      <div><dt>Entradas</dt><dd>${kg(r.entradas)}<small>kg</small></dd></div>
      <div><dt>Salidas</dt><dd>${kg(r.salidas)}<small>kg</small></dd></div>
      <div><dt>Saldo final</dt><dd>${kg(r.saldoFinal)}<small>kg</small></dd></div>
      ${p.kgPorUnidad ? `<div><dt>En unidades</dt><dd>${kg(r.saldoFinal / p.kgPorUnidad)}<small>${esc(p.unidad || 'und')}</small></dd></div>` : ''}`;
    $('#kp-tabla', panel).innerHTML = tabla(COL, r.lineas.map(l => ({ ...l, __attrs: `data-clic data-mov="${l.movimientoId}"` })),
      { vacioTexto: 'Sin movimientos de este producto en la bodega y el periodo',
        total: { fecha: '', tipo: '', origen: 'Saldo inicial ' + kg(r.saldoInicial), entrada: r.entradas, salida: r.salidas, saldo: r.saldoFinal } });
    montarIconos($('#kp-tabla', panel));
  };
  enlazarProducto($('#kp-producto', panel), p => p && cargar());
  ['kp-bodega', 'kp-desde', 'kp-hasta'].forEach(id => $('#' + id, panel).addEventListener('change', cargar));
  $('#kp-tabla', panel).addEventListener('click', async ev => {
    const c = ev.target.closest('[data-cert]');
    if (c) return verCertificado(c.dataset.cert);
    const f = ev.target.closest('tr[data-mov]');
    if (!f) return;
    try {
      const { datos } = await API.movimientos({ productoId: leerProducto($('#kp-producto', panel))?.id, desde: valor(panel, 'kp-desde'), hasta: valor(panel, 'kp-hasta') });
      const m = datos.find(x => String(x.id) === f.dataset.mov);
      if (m) verMovimiento(m);
    } catch (e) { aviso('No se abrió el movimiento', e.message, 'error'); }
  });
  exportar($('#kp-csv', panel), `kardex-producto-${hoyISO()}.csv`, COL, () => lineas);
  if (op.productoId && producto(op.productoId)) await cargar();
}
