/* ============================================================================
 *  INCASA · js/kardex-catalogo.js
 *  ---------------------------------------------------------------------------
 *  Administración → catálogo contable del KARDEX:
 *    Productos KARDEX · Centros de costo · Máquinas
 *  Se monta como pestañas del panel de Administración (GESTIONAR_CATALOGOS).
 *  ==========================================================================*/

import { API } from './api.js';
import { montarIconos } from './iconos.js';
import { $, esc, aviso, abrirModal, marcarCampos } from './ui.js';
import {
  catalogoKardex, centrosDe, opcionesCentros, CLASES, tabla, cargando, falloCarga, cabezaModal, pieModal,
  conCarga, valor, kg
} from './kardex-comun.js';

const estado = activo => activo
  ? '<span class="etiqueta etiqueta--ok">Activo</span>'
  : '<span class="etiqueta etiqueta--neutra">Inactivo</span>';

const casillaActivo = (activo, texto) => `
  <div class="campo campo--ancho">
    <label class="admin-casilla">
      <input id="kc-activo" type="checkbox" ${activo ? 'checked' : ''}>
      <span>Activo <small>${esc(texto)}</small></span>
    </label>
  </div>`;

const numOnull = v => v === '' ? null : Number(v);

/* ============================================================================
 *  PRODUCTOS
 * ==========================================================================*/

export async function pintarProductosKardex(panel) {
  cargando(panel, 'Cargando productos…');
  let c;
  try { c = await catalogoKardex(true); }
  catch (e) { return falloCarga(panel, e, () => pintarProductosKardex(panel)); }

  panel.innerHTML = `
    <div class="tarjeta">
      <div class="filtros">
        <div class="campo" style="flex:2 1 240px">
          <label for="kp-buscar">Buscar</label>
          <div class="campo__control"><i data-icono="search"></i>
            <input id="kp-buscar" type="search" placeholder="Id KARDEX, código contable o descripción"></div>
        </div>
        <div class="campo"><label for="kp-familia">Familia</label><select id="kp-familia">${opcionesCentros(centrosDe('PLANTA', 'ORIGEN'), '', 'Todas')}</select></div>
        <div class="campo"><label for="kp-tipo">Tipo</label>
          <select id="kp-tipo"><option value="">Todos</option>${c.tiposProducto.map(t => `<option value="${t.codigo}">${t.codigo} · ${esc(t.nombre)}</option>`).join('')}</select></div>
        <button class="btn btn--primario" id="kp-nuevo"><i data-icono="plus"></i> Agregar producto</button>
      </div>
      <div id="kp-tabla"></div>
      <div class="pie-tabla"><span id="kp-conteo"></span></div>
    </div>`;
  montarIconos(panel);

  const pintar = () => {
    const b = valor(panel, 'kp-buscar').toLowerCase();
    const fam = valor(panel, 'kp-familia'), tipo = valor(panel, 'kp-tipo');
    const lista = c.productos.filter(p =>
      (!b || `${p.idKardex || ''} ${p.codigoContable || ''} ${p.codigoAlterno || ''} ${p.nombre}`.toLowerCase().includes(b)) &&
      (!fam || String(p.familiaId) === fam) && (!tipo || p.tipoProducto === tipo));
    $('#kp-tabla', panel).innerHTML = tabla([
      { titulo: 'Código', valor: p => p.codigoContable || '—' },
      { titulo: 'Id KARDEX', valor: p => p.idKardex || '—' },
      { titulo: 'Cód. alterno', valor: p => p.codigoAlterno || '—' },
      { titulo: 'Descripción', clase: 'kx-texto', valor: p => p.nombre },
      { titulo: 'Familia', valor: p => p.familia || '—' },
      { titulo: 'Tipo', valor: p => p.tipoProducto || '—' },
      { titulo: 'Calibre', valor: p => p.calibre || '—' },
      { titulo: 'Presentación', valor: p => p.unidad ? `${p.unidad}${p.kgPorUnidad ? ' · ' + kg(p.kgPorUnidad) + ' kg' : ''}` : '—' },
      { titulo: 'Estado', valor: p => p.activo, html: p => estado(p.activo) }
    ], lista.slice(0, 400).map(p => ({ ...p, __attrs: `data-clic data-id="${p.id}"` })), { vacioTexto: 'Ningún producto coincide' });
    $('#kp-conteo', panel).textContent = `${lista.length} de ${c.productos.length} productos${lista.length > 400 ? ' · se muestran los primeros 400' : ''}`;
  };
  let espera;
  $('#kp-buscar', panel).addEventListener('input', () => { clearTimeout(espera); espera = setTimeout(pintar, 200); });
  ['kp-familia', 'kp-tipo'].forEach(id => $('#' + id, panel).addEventListener('change', pintar));
  const recargar = () => pintarProductosKardex(panel);
  $('#kp-nuevo', panel).addEventListener('click', () => modalProducto(null, c, recargar));
  $('#kp-tabla', panel).addEventListener('click', ev => {
    const f = ev.target.closest('tr[data-id]');
    if (f) modalProducto(c.productos.find(p => String(p.id) === f.dataset.id), c, recargar);
  });
  pintar();
}

function modalProducto(p, c, alGuardar) {
  const e = p || { activo: true };
  abrirModal({
    ancho: 'ancho',
    html: `
      ${cabezaModal({ sello: p ? 'ambar' : 'ok', icono: p ? 'pencil' : 'package', titulo: p ? `Editar ${e.idKardex || e.nombre}` : 'Nuevo producto del KARDEX',
                      texto: 'Catálogo «Cat. Prod»' })}
      <form novalidate>
        <div class="modal__cuerpo kx-modal">
          <div class="rejilla rejilla--3">
            <div class="campo campo--ancho"><label for="kc-nombre">Descripción <span class="obligatorio">*</span></label>
              <input id="kc-nombre" type="text" required maxlength="160" value="${esc(e.nombre || '')}"></div>
            <div class="campo"><label for="kc-id">Id KARDEX</label>
              <input id="kc-id" type="text" maxlength="24" spellcheck="false" value="${esc(e.idKardex || '')}" placeholder="TRE14">
              <small>Sin el prefijo SEM: ése se resuelve solo.</small></div>
            <div class="campo"><label for="kc-codigo">Código contable</label>
              <input id="kc-codigo" type="text" maxlength="16" spellcheck="false" value="${esc(e.codigoContable || '')}" placeholder="02-02-0052"></div>
            <div class="campo"><label for="kc-familia">Familia</label>
              <select id="kc-familia">${opcionesCentros(centrosDe('PLANTA', 'ORIGEN'), e.familiaId, 'Sin familia')}</select></div>
            <div class="campo"><label for="kc-tipo">Tipo de producto</label>
              <select id="kc-tipo"><option value="">Según el código</option>${c.tiposProducto.map(t => `<option value="${t.codigo}" ${t.codigo === e.tipoProducto ? 'selected' : ''}>${t.codigo} · ${esc(t.nombre)}</option>`).join('')}</select></div>
            <div class="campo"><label for="kc-calibre">Calibre</label><input id="kc-calibre" type="text" maxlength="16" value="${esc(e.calibre || '')}"></div>
            <div class="campo"><label for="kc-sae">SAE</label><input id="kc-sae" type="text" maxlength="12" value="${esc(e.sae || '')}"></div>
            <div class="campo"><label for="kc-unidad">Presentación</label>
              <select id="kc-unidad"><option value="">—</option>${c.unidades.map(u => `<option value="${u.id}" ${u.id === e.unidadId ? 'selected' : ''}>${esc(u.nombre)} (${esc(u.codigo)})</option>`).join('')}</select></div>
            <div class="campo"><label for="kc-kgu">kg por unidad</label><input id="kc-kgu" type="number" min="0" step="0.0001" value="${e.kgPorUnidad ?? ''}"></div>
            <div class="campo"><label for="kc-num">Número KARDEX</label><input id="kc-num" type="number" min="0" step="1" value="${e.numeroKardex ?? ''}"></div>
            <div class="campo campo--ancho"><label for="kc-obs">Observaciones</label><textarea id="kc-obs" maxlength="300">${esc(e.observaciones || '')}</textarea></div>
            ${p ? casillaActivo(e.activo, 'Desactivado deja de ofrecerse en movimientos nuevos.') : ''}
          </div>
        </div>
        ${pieModal(p ? 'Guardar cambios' : 'Agregar', p ? 'save' : 'plus')}
      </form>`,
    alMontar(caja, cerrar) {
      $('form', caja).addEventListener('submit', async ev => {
        ev.preventDefault();
        const d = {
          nombre: valor(caja, 'kc-nombre'), idKardex: valor(caja, 'kc-id') || null, codigoContable: valor(caja, 'kc-codigo') || null,
          familiaId: numOnull(valor(caja, 'kc-familia')), tipoProducto: valor(caja, 'kc-tipo') || null,
          calibre: valor(caja, 'kc-calibre') || null, sae: valor(caja, 'kc-sae') || null, unidadId: numOnull(valor(caja, 'kc-unidad')),
          kgPorUnidad: numOnull(valor(caja, 'kc-kgu')), numeroKardex: numOnull(valor(caja, 'kc-num')),
          observaciones: valor(caja, 'kc-obs') || null, activo: p ? $('#kc-activo', caja).checked : true
        };
        try {
          await conCarga($('button[type="submit"]', caja), () => API.guardarProductoKardex(p?.id, d));
          aviso(p ? 'Producto actualizado' : 'Producto agregado', d.nombre, 'ok');
          cerrar();
          alGuardar();
        } catch (er) {
          aviso('No se guardó', er.message, 'error');
          marcarCampos(er, { nombre: 'kc-nombre', idKardex: 'kc-id', codigoContable: 'kc-codigo', tipoProducto: 'kc-tipo',
            kgPorUnidad: 'kc-kgu', familiaId: 'kc-familia', unidadId: 'kc-unidad' }, caja);
        }
      });
    }
  });
}

/* ============================================================================
 *  CENTROS DE COSTO
 * ==========================================================================*/

export async function pintarCentros(panel) {
  cargando(panel, 'Cargando centros…');
  let c;
  try { c = await catalogoKardex(true); }
  catch (e) { return falloCarga(panel, e, () => pintarCentros(panel)); }
  const kardex = c.centros.filter(x => x.abreviatura);
  panel.innerHTML = `
    <p class="nota"><i data-icono="info"></i><span>
      La <b>abreviatura</b> identifica al centro en el KARDEX (TRE, GAL, SEM…). El código contable puede repetirse
      (00 = ALA e IMP; 05 = GAL y REG; 08 = ROL, ALT, ALG y ALR). Sólo las <b>bodegas</b> tienen existencias.</span></p>
    <div class="tarjeta">
      <div class="kx-cabeza"><div><h3>Centros de costo</h3><p>${kardex.length} centros del KARDEX</p></div>
        <div class="acciones"><button class="btn btn--primario" id="cc-nuevo"><i data-icono="plus"></i> Agregar centro</button></div></div>
      ${tabla([
        { titulo: 'Abrev.', valor: x => x.abreviatura, html: x => `<b class="num">${esc(x.abreviatura)}</b>` },
        { titulo: 'Código', valor: x => x.codigoContable || '—' },
        { titulo: 'Nombre', valor: x => x.nombre },
        { titulo: 'Clase', valor: x => CLASES[x.clase] || x.clase },
        { titulo: 'Se procesa en', valor: x => x.plantaId ? (c.porCentro.get(x.plantaId)?.abreviatura || '—') : '—' },
        { titulo: 'Estado', valor: x => x.activo, html: x => estado(x.activo) }
      ], kardex.map(x => ({ ...x, __attrs: `data-clic data-id="${x.id}"` })))}
    </div>`;
  montarIconos(panel);
  const recargar = () => pintarCentros(panel);
  $('#cc-nuevo', panel).addEventListener('click', () => modalCentro(null, c, recargar));
  panel.onclick = ev => {
    const f = ev.target.closest('tr[data-id]');
    if (f) modalCentro(c.centros.find(x => String(x.id) === f.dataset.id), c, recargar);
  };
}

function modalCentro(x, _c, alGuardar) {
  const e = x || { activo: true, clase: 'PLANTA' };
  abrirModal({
    html: `
      ${cabezaModal({ sello: x ? 'ambar' : 'ok', icono: 'factory', titulo: x ? `Editar ${e.abreviatura}` : 'Nuevo centro de costo', texto: 'Catálogo «Catalog CC»' })}
      <form novalidate>
        <div class="modal__cuerpo kx-modal"><div class="rejilla rejilla--2">
          <div class="campo"><label for="kc-abrev">Abreviatura <span class="obligatorio">*</span></label>
            <input id="kc-abrev" type="text" required maxlength="8" spellcheck="false" value="${esc(e.abreviatura || '')}"></div>
          <div class="campo"><label for="kc-cc">Código contable</label><input id="kc-cc" type="text" maxlength="8" value="${esc(e.codigoContable || '')}"></div>
          <div class="campo campo--ancho"><label for="kc-nom">Nombre <span class="obligatorio">*</span></label>
            <input id="kc-nom" type="text" required maxlength="80" value="${esc(e.nombre || '')}"></div>
          <div class="campo"><label for="kc-clase">Clase</label>
            <select id="kc-clase">${Object.entries(CLASES).map(([k, v]) => `<option value="${k}" ${k === e.clase ? 'selected' : ''}>${esc(v)}</option>`).join('')}</select></div>
          <div class="campo"><label for="kc-padre">Se procesa en <small>(opcional)</small></label>
            <select id="kc-padre">${opcionesCentros(centrosDe('PLANTA').filter(p => p.id !== e.id && !p.plantaId), e.plantaId, 'En sí mismo')}</select>
            <small>Agrupa sus diferencias en otra planta (p. ej. ALR → REC).</small></div>
          <div class="campo campo--ancho"><label for="kc-obs">Observaciones</label><textarea id="kc-obs" maxlength="300">${esc(e.observaciones || '')}</textarea></div>
          ${x ? casillaActivo(e.activo, 'Desactivado deja de ofrecerse en movimientos nuevos.') : ''}
        </div></div>
        ${pieModal(x ? 'Guardar cambios' : 'Agregar', x ? 'save' : 'plus')}
      </form>`,
    alMontar(caja, cerrar) {
      $('form', caja).addEventListener('submit', async ev => {
        ev.preventDefault();
        const d = {
          abreviatura: valor(caja, 'kc-abrev'), codigoContable: valor(caja, 'kc-cc') || null, nombre: valor(caja, 'kc-nom'),
          clase: valor(caja, 'kc-clase'), plantaId: numOnull(valor(caja, 'kc-padre')), observaciones: valor(caja, 'kc-obs') || null,
          activo: x ? $('#kc-activo', caja).checked : true
        };
        try {
          await conCarga($('button[type="submit"]', caja), () => API.guardarCentro(x?.id, d));
          aviso(x ? 'Centro actualizado' : 'Centro agregado', d.abreviatura, 'ok');
          cerrar();
          alGuardar();
        } catch (er) {
          aviso('No se guardó', er.message, 'error');
          marcarCampos(er, { abreviatura: 'kc-abrev', nombre: 'kc-nom', clase: 'kc-clase', plantaId: 'kc-padre' }, caja);
        }
      });
    }
  });
}

/* ============================================================================
 *  MÁQUINAS
 * ==========================================================================*/

export async function pintarMaquinas(panel) {
  cargando(panel, 'Cargando máquinas…');
  let c;
  try { c = await catalogoKardex(true); }
  catch (e) { return falloCarga(panel, e, () => pintarMaquinas(panel)); }
  panel.innerHTML = `
    <div class="tarjeta">
      <div class="kx-cabeza"><div><h3>Máquinas</h3><p>Las que se registran en las entradas de producción (columna «Maq» del KARDEX).</p></div>
        <div class="acciones"><button class="btn btn--primario" id="mq-nuevo"><i data-icono="plus"></i> Agregar máquina</button></div></div>
      ${tabla([
        { titulo: 'Planta', valor: m => m.area },
        { titulo: 'Código', valor: m => m.codigo, html: m => `<b class="num">${esc(m.codigo)}</b>` },
        { titulo: 'Descripción', clase: 'kx-texto', valor: m => m.descripcion || '' },
        { titulo: 'Estado', valor: m => m.activa, html: m => estado(m.activa) }
      ], c.maquinas.map(m => ({ ...m, __attrs: `data-clic data-id="${m.id}"` })), { vacioTexto: 'Sin máquinas registradas' })}
    </div>`;
  montarIconos(panel);
  const recargar = () => pintarMaquinas(panel);
  const modal = m => {
    const e = m || { activa: true };
    abrirModal({
      ancho: 'angosto',
      html: `
        ${cabezaModal({ sello: m ? 'ambar' : 'ok', icono: 'cable', titulo: m ? `Editar máquina ${e.codigo}` : 'Nueva máquina' })}
        <form novalidate>
          <div class="modal__cuerpo kx-modal"><div class="rejilla rejilla--1">
            <div class="campo"><label for="mq-area">Planta</label><select id="mq-area" required>${opcionesCentros(centrosDe('PLANTA'), e.areaId)}</select></div>
            <div class="campo"><label for="mq-codigo">Código <span class="obligatorio">*</span></label><input id="mq-codigo" type="text" required maxlength="10" value="${esc(e.codigo || '')}"></div>
            <div class="campo"><label for="mq-desc">Descripción</label><input id="mq-desc" type="text" maxlength="120" value="${esc(e.descripcion || '')}"></div>
            ${m ? `<div class="campo"><label class="admin-casilla"><input id="kc-activo" type="checkbox" ${e.activa ? 'checked' : ''}><span>Activa</span></label></div>` : ''}
          </div></div>
          ${pieModal(m ? 'Guardar cambios' : 'Agregar', m ? 'save' : 'plus')}
        </form>`,
      alMontar(caja, cerrar) {
        $('form', caja).addEventListener('submit', async ev => {
          ev.preventDefault();
          const d = { areaId: numOnull(valor(caja, 'mq-area')), codigo: valor(caja, 'mq-codigo'), descripcion: valor(caja, 'mq-desc') || null,
                      activa: m ? $('#kc-activo', caja).checked : true };
          try {
            await conCarga($('button[type="submit"]', caja), () => API.guardarMaquina(m?.id, d));
            aviso(m ? 'Máquina actualizada' : 'Máquina agregada', d.codigo, 'ok');
            cerrar();
            recargar();
          } catch (er) {
            aviso('No se guardó', er.message, 'error');
            marcarCampos(er, { areaId: 'mq-area', codigo: 'mq-codigo' }, caja);
          }
        });
      }
    });
  };
  $('#mq-nuevo', panel).addEventListener('click', () => modal(null));
  panel.onclick = ev => {
    const f = ev.target.closest('tr[data-id]');
    if (f) modal(c.maquinas.find(m => String(m.id) === f.dataset.id));
  };
}
