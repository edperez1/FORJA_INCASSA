/* ============================================================================
 *  INCASA · js/kardex-comun.js
 *  ---------------------------------------------------------------------------
 *  Piezas compartidas por las vistas del KARDEX (movimientos, inventario,
 *  reportes y control): catálogo en memoria, pestañas, tablas, buscadores de
 *  producto y formato de kilos. Ninguna llamada de red fuera de API.*.
 *  ==========================================================================*/

import '../css/admin.css';
import '../css/kardex.css';
import { API } from './api.js';
import { montarIconos } from './iconos.js';
import { $, $$, esc, miles, hoyISO, descargarCSV, abrirModal } from './ui.js';

/* ---------------------------------------------------------------------------
 *  Catálogo del KARDEX (centros, productos, máquinas, unidades, configuración)
 * -------------------------------------------------------------------------*/

let catalogo = null;
let pendiente = null;

export async function catalogoKardex(forzar = false) {
  if (catalogo && !forzar) return catalogo;
  if (!pendiente || forzar) {
    pendiente = API.kardexCatalogo().then(c => {
      catalogo = c;
      catalogo.porCentro = new Map(c.centros.map(x => [x.id, x]));
      catalogo.porProducto = new Map(c.productos.map(x => [x.id, x]));
      return c;
    }).finally(() => { pendiente = null; });
  }
  return pendiente;
}

export const centro = id => catalogo?.porCentro.get(Number(id));
export const producto = id => catalogo?.porProducto.get(Number(id));

/** «TRE · Trefilado» */
export const nombreCentro = c => !c ? '—' : (c.abreviatura ? `${c.abreviatura} · ${c.nombre}` : c.nombre);

/** «02-02-0052 · Trefilado Calibre 14 Estándar (TRE14)» */
export function nombreProducto(p) {
  if (!p) return '—';
  const id = p.idKardex ? ` (${p.idKardex})` : '';
  return p.codigoContable ? `${p.codigoContable} · ${p.nombre}${id}` : p.nombre + id;
}

export const CLASES = {
  BODEGA: 'Bodega', PLANTA: 'Planta', ORIGEN: 'Origen de materia prima',
  CONSUMO: 'Consumo interno', DESTINO: 'Destino'
};

export const centrosDe = (...clases) =>
  (catalogo?.centros || []).filter(c => c.activo && c.abreviatura && (!clases.length || clases.includes(c.clase)));

export function opcionesCentros(lista, elegido = '', vacio = 'Elige…') {
  return `<option value="">${esc(vacio)}</option>` + lista.map(c =>
    `<option value="${c.id}" ${String(c.id) === String(elegido) ? 'selected' : ''}>${esc(nombreCentro(c))}</option>`).join('');
}

export function opcionesBodegas(elegido = '') {
  return centrosDe('BODEGA').map(c =>
    `<option value="${c.id}" ${String(c.id) === String(elegido) ? 'selected' : ''}>${esc(nombreCentro(c))}</option>`).join('');
}

/**
 * Etapa del producto: el tipo TT de su código contable CC-TT-NNNN
 * (Catalog CC: 01 materia prima, 02 semielaborado —en proceso—, 03 duro,
 * 04 regalvanizado, 05 producto terminado, 06 desperdicio).
 */
export function etapa(codigoContable) {
  const tt = String(codigoContable || '').split('-')[1];
  if (!tt) return null;
  const t = (catalogo?.tiposProducto || []).find(x => x.codigo === tt);
  return { codigo: tt, nombre: t?.nombre || tt };
}

export function etiquetaEtapa(codigoContable) {
  const e = etapa(codigoContable);
  return e ? `<span class="kx-etapa kx-etapa--${esc(e.codigo)}" title="Tipo ${esc(e.codigo)} del código contable">${esc(e.nombre)}</span>` : '—';
}

export const idSem = () => centrosDe('BODEGA').find(c => c.abreviatura === 'SEM')?.id;

/* ---------------------------------------------------------------------------
 *  Buscador de producto: <input list> con todo el catálogo. El valor visible
 *  es la etiqueta; el id viaja en data-id. Acepta escribir el Id KARDEX o el
 *  código contable directamente (TRE14, 02-02-0052).
 * -------------------------------------------------------------------------*/

let listaProductos = 0;

export function campoProducto({ id, etiqueta = 'Producto', elegido = null, obligatorio = true, ayuda = '' }) {
  const lista = `kx-productos-${++listaProductos}`;
  const p = elegido ? producto(elegido) : null;
  return `
    <div class="campo campo--ancho">
      <label for="${id}">${esc(etiqueta)} ${obligatorio ? '<span class="obligatorio">*</span>' : '<small>(opcional)</small>'}</label>
      <div class="campo__control">
        <i data-icono="search"></i>
        <input id="${id}" type="text" list="${lista}" autocomplete="off" spellcheck="false"
               ${obligatorio ? 'required' : ''} placeholder="Id KARDEX, código contable o descripción"
               value="${esc(p ? nombreProducto(p) : '')}" data-id="${p ? p.id : ''}">
      </div>
      <datalist id="${lista}">
        ${(catalogo?.productos || []).filter(x => x.activo).map(x => `<option value="${esc(nombreProducto(x))}"></option>`).join('')}
      </datalist>
      ${ayuda ? `<small>${esc(ayuda)}</small>` : ''}
    </div>`;
}

/** Resuelve el texto del buscador a un producto (o null). */
export function leerProducto(input) {
  const t = input.value.trim();
  if (!t) { input.dataset.id = ''; return null; }
  const lista = catalogo?.productos || [];
  const T = t.toUpperCase();
  const p = lista.find(x => nombreProducto(x) === t)
         || lista.find(x => (x.idKardex || '').toUpperCase() === T)
         || lista.find(x => x.codigoContable === t)
         || lista.find(x => x.codigoAlterno && x.codigoAlterno.toUpperCase() === T)
         || lista.find(x => x.idKardex && T === ('SEM' + x.idKardex.toUpperCase()));
  input.dataset.id = p ? p.id : '';
  return p || null;
}

export function enlazarProducto(input, alCambiar) {
  const resolver = () => {
    const p = leerProducto(input);
    if (p && input.value !== nombreProducto(p)) input.value = nombreProducto(p);
    alCambiar?.(p);
  };
  input.addEventListener('change', resolver);
  input.addEventListener('blur', resolver);
}

/* ---------------------------------------------------------------------------
 *  Formato
 * -------------------------------------------------------------------------*/

export const kg = (n, dec = 2) => (n == null || Number.isNaN(Number(n))) ? '—' : miles(Number(n), dec);
export const kgEntero = n => kg(n, 0);
export const ton = n => n == null ? '—' : miles(Number(n) / 1000, 3);

export function fechaCorta(iso) {
  if (!iso) return '—';
  const [a, m, d] = String(iso).slice(0, 10).split('-');
  return `${d}/${m}/${a}`;
}

export function inicioDeMes(desplazamientoMeses = 0) {
  const h = new Date(hoyISO() + 'T12:00:00');
  const d = new Date(h.getFullYear(), h.getMonth() + desplazamientoMeses, 1);
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-01`;
}

export const TIPOS = {
  I:   { nombre: 'Saldo inicial',        corto: 'Inicial',     tono: 'neutra', icono: 'inbox' },
  E:   { nombre: 'Entrada de producción', corto: 'Entrada',     tono: 'ok',     icono: 'arrow-down-to-line' },
  S:   { nombre: 'Salida de bodega',     corto: 'Salida',      tono: 'ambar',  icono: 'arrow-up-from-line' },
  D:   { nombre: 'Devolución',           corto: 'Devolución',  tono: 'neutra', icono: 'rotate-ccw' },
  T:   { nombre: 'Producto terminado',   corto: 'Terminado',   tono: 'ok',     icono: 'package-check' },
  DES: { nombre: 'Desperdicio',          corto: 'Desperdicio', tono: 'error',  icono: 'trash-2' },
  TR:  { nombre: 'Traslado',             corto: 'Traslado',    tono: 'neutra', icono: 'truck' },
  AJ:  { nombre: 'Ajuste por inventario', corto: 'Ajuste',     tono: 'ambar',  icono: 'clipboard-list' }
};

export const etiquetaTipo = t =>
  `<span class="etiqueta etiqueta--${TIPOS[t]?.tono || 'neutra'} kx-tipo" title="${esc(TIPOS[t]?.nombre || t)}">${esc(t)}</span>`;

export const ESTADOS_CERT = {
  EN_BODEGA:  { texto: 'En bodega',  tono: 'ok' },
  EN_PLANTA:  { texto: 'En planta',  tono: 'ambar' },
  DESPACHADO: { texto: 'Despachado', tono: 'neutra' },
  SIN_UBICAR: { texto: 'Sin movimientos', tono: 'neutra' },
  ANULADO:    { texto: 'Anulado',    tono: 'error' }
};

export const etiquetaEstadoCert = e =>
  `<span class="etiqueta etiqueta--${ESTADOS_CERT[e]?.tono || 'neutra'}">${esc(ESTADOS_CERT[e]?.texto || e)}</span>`;

/* ---------------------------------------------------------------------------
 *  Estructura: pestañas, vacíos, carga, error
 * -------------------------------------------------------------------------*/

export function vacio(icono, titulo, texto = '') {
  return `
    <div class="vacio">
      <i data-icono="${icono}"></i>
      <b>${esc(titulo)}</b>
      ${texto ? `<p>${esc(texto)}</p>` : ''}
    </div>`;
}

export function cargando(panel, texto = 'Cargando…') {
  panel.innerHTML = `<div class="tarjeta">${vacio('refresh-cw', texto)}</div>`;
  montarIconos(panel);
}

export function falloCarga(panel, error, reintentar) {
  panel.innerHTML = `
    <div class="tarjeta">
      <div class="vacio">
        <i data-icono="triangle-alert"></i>
        <b>No se pudo cargar</b>
        <p>${esc(error?.message || 'Error desconocido')}</p>
        <button type="button" class="btn btn--linea btn--sm" data-reintentar>
          <i data-icono="refresh-cw"></i> Reintentar
        </button>
      </div>
    </div>`;
  montarIconos(panel);
  $('[data-reintentar]', panel)?.addEventListener('click', reintentar);
}

/**
 * Vista con encabezado y subpestañas (mismo patrón ARIA que Administración).
 * Cada pestaña: { id, texto, icono, permiso?, pintar(panel, ctx) }.
 * `ctx.vigente()` dice si el pintado sigue siendo el actual.
 */
export function montarPestanas(contenedor, { clave, rotulo, titulo, acciones = '', pestanas, puede }) {
  const visibles = pestanas.filter(p => !p.permiso || puede(p.permiso));
  contenedor.innerHTML = `
    <div class="encabezado-vista">
      <div>
        <p class="rotulo">${esc(rotulo)}</p>
        <h2>${esc(titulo)}</h2>
      </div>
      <div class="acciones">${acciones}</div>
    </div>
    <div class="subpestanas" role="tablist" aria-label="${esc(titulo)}">
      ${visibles.map(p => `
        <button type="button" role="tab" id="${clave}-tab-${p.id}" data-pestana="${p.id}"
                aria-controls="${clave}-panel" aria-selected="false" tabindex="-1">
          <i data-icono="${p.icono}"></i> ${esc(p.texto)}
        </button>`).join('')}
    </div>
    <div id="${clave}-panel" role="tabpanel"></div>`;
  montarIconos(contenedor);

  const botones = $$('[data-pestana]', contenedor);
  const panel = $(`#${clave}-panel`, contenedor);
  let turno = 0;
  let actual = null;

  const activar = (id, enfocar = false, opciones = {}) => {
    const p = visibles.find(x => x.id === id) || visibles[0];
    if (!p) return;
    actual = p.id;
    botones.forEach(b => {
      const sel = b.dataset.pestana === p.id;
      b.setAttribute('aria-selected', String(sel));
      b.tabIndex = sel ? 0 : -1;
      if (sel && enfocar) b.focus();
    });
    panel.setAttribute('aria-labelledby', `${clave}-tab-${p.id}`);
    try { sessionStorage.setItem('incasa_' + clave, p.id); } catch { /* sin persistencia */ }
    const mio = ++turno;
    panel.onclick = null;
    return p.pintar(panel, { vigente: () => mio === turno && panel.isConnected, opciones, ir: activar });
  };

  botones.forEach(b => b.addEventListener('click', () => activar(b.dataset.pestana)));
  $('.subpestanas', contenedor).addEventListener('keydown', ev => {
    if (ev.key !== 'ArrowRight' && ev.key !== 'ArrowLeft') return;
    ev.preventDefault();
    const i = botones.findIndex(b => b.getAttribute('aria-selected') === 'true');
    const s = botones[(i + (ev.key === 'ArrowRight' ? 1 : -1) + botones.length) % botones.length];
    activar(s.dataset.pestana, true);
  });

  let guardada = null;
  try { guardada = sessionStorage.getItem('incasa_' + clave); } catch { /* */ }
  activar(guardada);
  return { activar, recargar: () => activar(actual), panel };
}

/* ---------------------------------------------------------------------------
 *  Modales
 * -------------------------------------------------------------------------*/

export function cabezaModal({ sello = 'info', icono, titulo, texto }) {
  return `
    <div class="modal__cabeza">
      <span class="modal__sello modal__sello--${sello}"><i data-icono="${icono}"></i></span>
      <div>
        <h3>${esc(titulo)}</h3>
        ${texto ? `<p>${esc(texto)}</p>` : ''}
      </div>
      <button type="button" class="btn-icono modal__cerrar" data-cerrar aria-label="Cerrar">
        <i data-icono="x"></i>
      </button>
    </div>`;
}

export function pieModal(textoGuardar, icono = 'save', extra = '') {
  return `
    <div class="modal__pie">
      ${extra}
      <button type="button" class="btn btn--fantasma" data-cerrar>Cancelar</button>
      <button type="submit" class="btn btn--primario">
        <i data-icono="${icono}"></i> ${esc(textoGuardar)}
      </button>
    </div>`;
}

export async function conCarga(boton, accion) {
  boton.dataset.cargando = 'si';
  boton.disabled = true;
  try { return await accion(); }
  finally { delete boton.dataset.cargando; boton.disabled = false; }
}

/* ---------------------------------------------------------------------------
 *  Tablas de reporte con total y exportación
 * -------------------------------------------------------------------------*/

/**
 * columnas: [{ titulo, valor(fila), num?, html?(fila), clase? }]
 * Devuelve el HTML de la tabla; `total` es una fila más (opcional).
 */
export function tabla(columnas, filas, { total = null, vacioTexto = 'Sin datos en el periodo', clase = '' } = {}) {
  if (!filas.length) return vacio('inbox', vacioTexto);
  const celda = (c, f, etiqueta = 'td') => {
    const contenido = c.html ? c.html(f) : esc(c.valor(f) ?? '—');
    return `<${etiqueta} class="${c.num ? 'num' : ''} ${c.clase || ''}">${contenido}</${etiqueta}>`;
  };
  return `
    <div class="tabla-scroll">
      <table class="kx-tabla ${clase}">
        <thead><tr>${columnas.map(c => `<th class="${c.num ? 'num' : ''}">${esc(c.titulo)}</th>`).join('')}</tr></thead>
        <tbody>${filas.map(f => `<tr ${f.__attrs || ''}>${columnas.map(c => celda(c, f)).join('')}</tr>`).join('')}</tbody>
        ${total ? `<tfoot><tr>${columnas.map(c => celda(c, total, 'th')).join('')}</tr></tfoot>` : ''}
      </table>
    </div>`;
}

export function exportar(boton, nombre, columnas, filasFn) {
  boton?.addEventListener('click', () => {
    const filas = filasFn();
    if (!filas.length) return;
    descargarCSV(filas, columnas.map(c => ({ titulo: c.titulo, valor: c.exportar || c.valor })), nombre);
  });
}

/** Filtro de rango de fechas estándar. */
export function campoRango(prefijo, desde, hasta) {
  return `
    <div class="campo">
      <label for="${prefijo}-desde">Desde</label>
      <input id="${prefijo}-desde" type="date" value="${esc(desde)}">
    </div>
    <div class="campo">
      <label for="${prefijo}-hasta">Hasta</label>
      <input id="${prefijo}-hasta" type="date" value="${esc(hasta)}">
    </div>`;
}

export const valor = (raiz, id) => $('#' + id, raiz)?.value.trim() ?? '';

/** Notas del servidor («cómo se calcula») debajo de un reporte. */
export const notas = lista => !lista?.length ? '' : `
  <ul class="kx-notas">${lista.map(n => `<li>${esc(n)}</li>`).join('')}</ul>`;

/**
 * Diálogo con un campo de texto (motivo de anulación, observaciones).
 * Resuelve el texto escrito o null si se cancela.
 */
export function pedirTexto({ titulo, texto = '', etiqueta = 'Motivo', aceptar = 'Confirmar', peligro = true, obligatorio = true }) {
  return new Promise(resolver => {
    let r = null;
    abrirModal({
      ancho: 'angosto',
      alCerrar: () => resolver(r),
      html: `
        ${cabezaModal({ sello: peligro ? 'ambar' : 'info', icono: peligro ? 'triangle-alert' : 'info', titulo, texto })}
        <form novalidate>
          <div class="modal__cuerpo kx-modal">
            <div class="campo">
              <label for="kx-pedir">${esc(etiqueta)} ${obligatorio ? '<span class="obligatorio">*</span>' : ''}</label>
              <textarea id="kx-pedir" maxlength="300" ${obligatorio ? 'required' : ''}></textarea>
            </div>
          </div>
          <div class="modal__pie">
            <button type="button" class="btn btn--fantasma" data-cerrar>Cancelar</button>
            <button type="submit" class="btn ${peligro ? 'btn--peligro' : 'btn--primario'}">${esc(aceptar)}</button>
          </div>
        </form>`,
      alMontar(caja, cerrar) {
        $('form', caja).addEventListener('submit', ev => {
          ev.preventDefault();
          const v = $('#kx-pedir', caja).value.trim();
          if (obligatorio && !v) { $('#kx-pedir', caja).reportValidity(); return; }
          r = v;
          cerrar();
        });
      }
    });
  });
}
