/* ============================================================================
 *  INCASA · js/vista-movimientos.js
 *  ---------------------------------------------------------------------------
 *  El KARDEX como en el Excel:
 *    · pestañas de hoja abajo del título, igual que el libro: ALA, TRE, GAL,
 *      CP ZN, DIF SEM, DIF PT, Prod. Mes, CONS, DES (y «Movimientos» = todo);
 *    · una fila para teclear con las mismas columnas de la hoja Movimientos
 *      (Base, Origen, Bodega, Maq, Turn, Trans, Fecha, Peso, Cert.); el sistema
 *      calcula lo que el Excel sacaba con fórmulas mientras se escribe;
 *    · la tabla en el orden de columnas del Excel, con borrar fila.
 *  ==========================================================================*/

import { API } from './api.js';
import { Estado } from './estado.js';
import { montarIconos } from './iconos.js';
import { $, esc, aviso, puede, hoyISO, miles, confirmar, descargarCSV } from './ui.js';
import {
  catalogoKardex, centro, centrosDe, opcionesCentros, kg, fechaCorta, TIPOS, etiquetaTipo, tabla,
  valor, exportar, cargando, falloCarga, etapa, etiquetaEtapa, inicioDeMes, campoRango, notas
} from './kardex-comun.js';
import { registrarMovimiento, verMovimiento, verCertificado } from './kardex-modales.js';
import { chipsPeriodo, enlazarChips, exportarFormatoKardex } from './kardex-periodo.js';
import { pintarDiferencias, pintarProduccion, pintarConsumos, pintarZinc, pintarBalance, pintarControl } from './vista-kardex.js';
import { pintarExistencias, pintarBobinas, pintarKardexBodega, pintarKardexProducto } from './vista-inventario.js';
import { pintarPeriodos, pintarConteos, pintarImportar } from './vista-control.js';
import { pintarProductosKardex, pintarCentros, pintarMaquinas } from './kardex-catalogo.js';

const POR_PAGINA = 100;

/*
 * Las pestañas del libro, en el MISMO orden y con los colores del Excel
 * «KARDEX Noviembre 3» (hojas visibles), y debajo lo que el sistema añade.
 *   seccion → hoja de kardex por producto (ALA, TRE, GAL) + sus movimientos
 *   pintar  → pantalla completa de esa hoja
 */
const HOJAS = [
  { id: 'NLEVFIS', texto: 'N Lev Fis', color: 'tre', pintar: pintarConteos,
    ayuda: 'Levantamiento físico: lo contado contra el KARDEX, con su diferencia y ajuste' },
  { id: 'CATCC', texto: 'Catalog CC', color: 'neutro', pintar: pintarCatalogoCC,
    ayuda: 'Centros de costo (plantas, bodegas, destinos) y máquinas' },
  { id: 'CATPROD', texto: 'Cat. Prod', color: 'amarillo', pintar: p => pintarProductosKardex(p),
    ayuda: 'Catálogo de productos: Id, código contable, descripción, unidad y número' },
  { id: 'todo', texto: 'Movimientos', color: 'amarillo', ayuda: 'El libro: todas las entradas, salidas y devoluciones' },
  { id: 'ALA', texto: 'ALA', color: 'ala', seccion: 'ALA', ayuda: 'Alambrón y materia prima' },
  { id: 'TRE', texto: 'TRE', color: 'tre', seccion: 'TRE', ayuda: 'Trefilado, retrefilado y rollo quintaleado' },
  { id: 'GAL', texto: 'GAL', color: 'gal', seccion: 'GAL', ayuda: 'Galvanizado primera, segunda, duro y regalvanizado' },
  { id: 'CPZN', texto: 'CP ZN', color: 'verde', pintar: pintarZinc, ayuda: 'Capa de zinc real contra teórica' },
  { id: 'DIFSEM', texto: 'DIF SEM', color: 'verde', pintar: pintarDiferencias, opciones: { grupo: 'SEMIELABORADO' },
    ayuda: 'Producción real contra informada, plantas de semielaborado' },
  { id: 'DIFPT', texto: 'DIF PT', color: 'verde', pintar: pintarDiferencias, opciones: { grupo: 'TERMINADO' },
    ayuda: 'Producción real contra informada, plantas de producto terminado' },
  { id: 'PRODMES', texto: 'Prod. Mes', color: 'claro', pintar: pintarProduccion, ayuda: 'Producción del mes por planta, turno y máquina' },
  { id: 'CONS', texto: 'CONS', color: 'cons', pintar: pintarConsumos, ayuda: 'Consumo aplicado en contabilidad y por aplicar' },
  { id: 'DES', texto: 'DES', color: 'des', seccion: 'DES', ayuda: 'Desperdicio por producto y planta' },

  { id: 'existencias', texto: 'Existencias', grupo: 2, pintar: pintarExistencias, ayuda: 'Cuánto hay hoy en cada bodega, por producto' },
  { id: 'bobinas', texto: 'Bobinas', grupo: 2, pintar: pintarBobinas, ayuda: 'Cada certificado: dónde está la bobina y su recorrido' },
  { id: 'producto', texto: 'Kardex de producto', grupo: 2, pintar: pintarKardexProducto, ayuda: 'Un producto, movimiento por movimiento, con saldo corrido' },
  { id: 'control', texto: 'Control de certificados', grupo: 2, pintar: pintarControl, ayuda: 'Las columnas Repite, Dif. y Num del Excel' },
  { id: 'balance', texto: 'Balance', grupo: 2, pintar: pintarBalance, ayuda: 'Balance de materiales por bodega (Bal. Mat.)' },
  { id: 'periodos', texto: 'Cierre de mes', grupo: 2, pintar: pintarPeriodos, ayuda: 'Cerrar el mes para que nadie lo cambie' },
  { id: 'importar', texto: 'Cargar y borrar datos', grupo: 2, permiso: 'GESTIONAR_INVENTARIO', pintar: pintarImportar,
    ayuda: 'Importar la hoja Movimientos, cargar los datos del Excel o empezar de cero' }
];

/** Catalog CC del Excel = centros + máquinas. */
async function pintarCatalogoCC(panel) {
  panel.innerHTML = '<div data-cc></div><div data-maq style="margin-top:18px"></div>';
  await pintarCentros(panel.querySelector('[data-cc]'));
  await pintarMaquinas(panel.querySelector('[data-maq]'));
}

const CLAVE_HOJA = 'incasa_kardex_hoja';
const CLAVE_MODO = 'incasa_kardex_modo';

/** Base como en el Excel: «SEM» + Id cuando sale de la bodega SEM. */
const base = m => {
  const o = centro(m.origenId);
  return ((m.tipo === 'S' || m.tipo === 'TR') && o?.abreviatura === 'SEM' ? 'SEM' : '') + (m.idKardex || m.codigoContable || '');
};
const abrev = id => centro(id)?.abreviatura || '';
const codigoCentro = id => centro(id)?.codigoContable || '';

const COLUMNAS = [
  { titulo: 'Base', valor: m => base(m), html: m => `<b>${esc(base(m))}</b>` },
  { titulo: 'Código', valor: m => m.codigoContable || '' },
  { titulo: 'Origen', valor: m => codigoCentro(m.origenId),
    html: m => m.origenId ? `${esc(abrev(m.origenId))}<span class="kx-sub">${esc(codigoCentro(m.origenId))}</span>` : '—' },
  { titulo: 'Bodega', valor: m => abrev(m.destinoId), html: m => `<b>${esc(abrev(m.destinoId) || '—')}</b>` },
  { titulo: 'Destino', valor: m => codigoCentro(m.destinoId) },
  { titulo: 'Descripción', clase: 'kx-texto', valor: m => m.producto,
    html: m => `${esc(m.producto)}<span class="kx-sub">${etiquetaEtapa(m.codigoContable)}</span>` },
  { titulo: 'Maq', valor: m => m.maquina || '' },
  { titulo: 'Turn', valor: m => m.turno || '' },
  { titulo: 'Trans', valor: m => m.tipo === 'DES' ? 'E' : m.tipo, html: m => etiquetaTipo(m.tipo) },
  { titulo: 'Fecha', valor: m => fechaCorta(m.fecha) },
  { titulo: 'Peso (kg)', num: true, valor: m => kg(m.pesoKg), exportar: m => m.pesoKg },
  { titulo: 'Cert.', valor: m => m.certificado || '',
    html: m => m.certificado ? `<button type="button" class="btn btn--fantasma btn--sm" data-cert="${esc(m.certificado)}">${esc(m.certificado)}</button>` : '—' },
  { titulo: '', valor: () => '', exportar: null,
    html: m => puede('REGISTRAR_MOVIMIENTOS') && !m.anuladoEn
      ? `<button type="button" class="btn-icono btn-icono--peligro" data-borrar="${m.id}" title="Borrar esta fila" aria-label="Borrar esta fila"><i data-icono="trash-2"></i></button>` : '' }
];

export const VistaMovimientos = {
  raiz: null,
  pagina: 1,
  hoja: 'todo',
  ultimo: { datos: [], meta: {} },

  async montar(raiz) {
    this.raiz = raiz;
    cargando(raiz, 'Cargando el KARDEX…');
    try { await catalogoKardex(); }
    catch (e) { return falloCarga(raiz, e, () => this.montar(raiz)); }
    try { this.hoja = sessionStorage.getItem(CLAVE_HOJA) || 'todo'; } catch { /* */ }

    const visibles = HOJAS.filter(h => !h.permiso || puede(h.permiso));
    const boton = h => `<button type="button" role="tab" class="kx-hoja kx-hoja--${h.color || 'sistema'}" data-hoja="${h.id}"
                  title="${esc(h.ayuda)}" aria-selected="false">${esc(h.texto)}</button>`;
    raiz.innerHTML = `
      <div class="encabezado-vista">
        <div>
          <p class="rotulo">Las mismas hojas del Excel KARDEX</p>
          <h2>KARDEX</h2>
        </div>
        <div class="acciones">
          <button class="btn btn--linea" id="mv-kardex" title="Mismas columnas que la hoja Movimientos del Excel">
            <i data-icono="file-down"></i> Exportar formato KARDEX</button>
          ${puede('REGISTRAR_MOVIMIENTOS') ? `
            <button class="btn btn--fantasma" id="mv-nuevo" title="Formulario con todas las opciones">
              <i data-icono="plus"></i> Formulario completo</button>` : ''}
        </div>
      </div>

      <nav class="kx-hojas" role="tablist" aria-label="Hojas del KARDEX">
        ${visibles.filter(h => !h.grupo).map(boton).join('')}
      </nav>
      <nav class="kx-hojas kx-hojas--sistema" role="tablist" aria-label="Además en el sistema">
        <span class="kx-hojas__rotulo">Además</span>
        ${visibles.filter(h => h.grupo).map(boton).join('')}
      </nav>
      <div id="mv-cuerpo"></div>`;
    montarIconos(raiz);

    $('#mv-kardex', raiz).addEventListener('click', () => exportarFormatoKardex());
    $('#mv-nuevo', raiz)?.addEventListener('click', () => registrarMovimiento());
    raiz.addEventListener('click', ev => {
      const b = ev.target.closest('.kx-hojas [data-hoja]');
      if (b) this.abrirHoja(b.dataset.hoja);
    });
    Estado.on('kardex', () => { if (this.raiz?.isConnected && !this.raiz.hidden) this.buscar(this.pagina); });
    this.abrirHoja(this.hoja);
  },

  alMostrar() { if (this.raiz?.childElementCount) this.buscar(this.pagina); },

  abrirHoja(id, opciones = null) {
    const h = HOJAS.find(x => x.id === id && (!x.permiso || puede(x.permiso))) || HOJAS.find(x => x.id === 'todo');
    this.hoja = h.id;
    try { sessionStorage.setItem(CLAVE_HOJA, h.id); } catch { /* */ }
    this.raiz.querySelectorAll('[data-hoja]').forEach(b => b.setAttribute('aria-selected', String(b.dataset.hoja === h.id)));
    const cuerpo = $('#mv-cuerpo', this.raiz);
    cuerpo.onclick = null;
    const ctx = sub => ({
      vigente: () => this.hoja === h.id && sub.isConnected,
      opciones: { ...(h.opciones || {}), ...(opciones || {}) },
      ir: () => {},
      alProducto: (productoId, bodegaId) => this.abrirHoja('producto', { productoId, bodegaId })
    });
    const ayuda = `<p class="kx-hoja-ayuda"><i data-icono="info"></i> <b>${esc(h.texto)}</b> · ${esc(h.ayuda)}</p>`;

    if (h.pintar) {
      cuerpo.innerHTML = `${ayuda}<div data-sub></div>`;
      montarIconos(cuerpo);
      const sub = cuerpo.querySelector('[data-sub]');
      return h.pintar(sub, ctx(sub));
    }
    if (!h.seccion) { cuerpo.innerHTML = `${ayuda}<div data-sub></div>`; montarIconos(cuerpo); return this.pintarLibro(cuerpo.querySelector('[data-sub]'), h); }

    // ALA, TRE, GAL, DES: la hoja como en el Excel y, al lado, sus movimientos.
    let modo = 'hoja';
    try { modo = sessionStorage.getItem(CLAVE_MODO) || 'hoja'; } catch { /* */ }
    cuerpo.innerHTML = `
      ${ayuda}
      <div class="kx-segmentos kx-modo" role="radiogroup" aria-label="Qué ver de la hoja ${esc(h.texto)}">
        <label class="kx-segmento"><input type="radio" name="mv-modo" value="hoja" ${modo === 'hoja' ? 'checked' : ''}><span>Hoja ${esc(h.texto)} · resumen por producto</span></label>
        <label class="kx-segmento"><input type="radio" name="mv-modo" value="movs" ${modo === 'movs' ? 'checked' : ''}><span>Movimientos de ${esc(h.texto)}</span></label>
      </div>
      <div data-sub></div>`;
    montarIconos(cuerpo);
    const sub = cuerpo.querySelector('[data-sub]');
    const pintar = () => {
      const m = cuerpo.querySelector('input[name="mv-modo"]:checked').value;
      try { sessionStorage.setItem(CLAVE_MODO, m); } catch { /* */ }
      sub.innerHTML = '';
      sub.onclick = null;
      if (m === 'movs') return this.pintarLibro(sub, h);
      if (h.seccion === 'DES') return pintarDesperdicio(sub, ctx(sub));
      return pintarKardexBodega(sub, { ...ctx(sub), opciones: { seccion: h.seccion } });
    };
    cuerpo.querySelectorAll('input[name="mv-modo"]').forEach(r => r.addEventListener('change', pintar));
    pintar();
  },

  /* ---------------------------------------------------------------------
   *  Libro: fila para teclear + filtros + tabla
   * -------------------------------------------------------------------*/
  pintarLibro(cuerpo, h) {
    const puedeEscribir = puede('REGISTRAR_MOVIMIENTOS');
    const bodegas = centrosDe().map(c => `<option value="${esc(c.abreviatura)}">${esc(c.nombre)}</option>`).join('');
    cuerpo.innerHTML = `
      ${puedeEscribir ? `
      <form class="tarjeta kx-captura" id="mv-fila" novalidate autocomplete="off">
        <div class="kx-captura__titulo"><b>Nueva fila</b><span>Se teclea igual que en la hoja Movimientos. Enter para guardar.</span></div>
        <div class="kx-captura__fila">
          <label class="kx-c kx-c--base"><span>Base</span><input id="f-base" list="f-bases" placeholder="GALP10" spellcheck="false" required></label>
          <label class="kx-c"><span>Origen</span><input id="f-origen" list="f-centros" placeholder="solo en D" spellcheck="false"></label>
          <label class="kx-c"><span>Bodega</span><input id="f-bodega" list="f-centros" placeholder="SEM" spellcheck="false" required></label>
          <label class="kx-c kx-c--corto"><span>Maq</span><input id="f-maq" inputmode="numeric" placeholder="—"></label>
          <label class="kx-c kx-c--corto"><span>Turn</span><select id="f-turno"><option value=""></option><option>A</option><option>B</option></select></label>
          <label class="kx-c kx-c--corto"><span>Trans</span><select id="f-trans">${['I', 'E', 'S', 'D', 'T'].map(t => `<option ${t === 'E' ? 'selected' : ''}>${t}</option>`).join('')}</select></label>
          <label class="kx-c kx-c--fecha"><span>Fecha</span><input id="f-fecha" type="date" value="${hoyISO()}" max="${hoyISO(1)}"></label>
          <label class="kx-c"><span>Peso (kg)</span><input id="f-peso" type="number" min="0.01" step="0.01" inputmode="decimal" placeholder="0"></label>
          <label class="kx-c"><span>Cert.</span><input id="f-cert" inputmode="numeric" placeholder="290733" spellcheck="false"></label>
          <button type="submit" class="btn btn--primario kx-c__guardar"><i data-icono="plus"></i> Agregar</button>
        </div>
        <div class="kx-captura__calc" id="f-calc" aria-live="polite"></div>
        <datalist id="f-bases"></datalist>
        <datalist id="f-centros">${bodegas}</datalist>
      </form>` : ''}

      <dl class="kx-cifras" id="mv-cifras"></dl>

      <div class="tarjeta">
        ${chipsPeriodo('mv')}
        <div class="filtros kx-filtros-compactos">
          <div class="campo">
            <label for="mv-buscar">Buscar</label>
            <div class="campo__control">
              <i data-icono="search"></i>
              <input id="mv-buscar" type="search" placeholder="Base, código, certificado, descripción…">
            </div>
          </div>
          <div class="campo"><label for="mv-desde">Desde</label><input id="mv-desde" type="date" value="${inicioDeMes()}"></div>
          <div class="campo"><label for="mv-hasta">Hasta</label><input id="mv-hasta" type="date" value="${hoyISO()}"></div>
          <div class="campo">
            <label for="mv-tipo">Trans</label>
            <select id="mv-tipo"><option value="">Todas</option>
              ${Object.entries(TIPOS).map(([k, t]) => `<option value="${k}">${k} · ${esc(t.nombre)}</option>`).join('')}</select>
          </div>
          <div class="campo">
            <label for="mv-turno">Turno</label>
            <select id="mv-turno"><option value="">Todos</option><option value="A">A</option><option value="B">B</option><option value="-">Sin turno</option></select>
          </div>
          <button class="btn btn--fantasma" id="mv-csv" title="Exporta lo que ves en la tabla"><i data-icono="file-down"></i> CSV de la tabla</button>
        </div>
        <div id="mv-tabla"></div>
        <div class="pie-tabla">
          <span id="mv-conteo">—</span>
          <span class="acciones">
            <button class="btn btn--fantasma btn--sm" id="mv-ant"><i data-icono="rotate-ccw"></i> Anteriores</button>
            <button class="btn btn--fantasma btn--sm" id="mv-sig">Siguientes <i data-icono="arrow-right"></i></button>
          </span>
        </div>
      </div>`;
    montarIconos(cuerpo);

    const r = cuerpo;
    let espera;
    $('#mv-buscar', r).addEventListener('input', () => { clearTimeout(espera); espera = setTimeout(() => this.buscar(1), 350); });
    ['mv-tipo', 'mv-turno', 'mv-desde', 'mv-hasta'].forEach(id => $('#' + id, r).addEventListener('change', () => this.buscar(1)));
    enlazarChips(r, 'mv', () => this.buscar(1));
    $('#mv-ant', r).addEventListener('click', () => this.pagina > 1 && this.buscar(this.pagina - 1));
    $('#mv-sig', r).addEventListener('click', () => this.buscar(this.pagina + 1));
    $('#mv-tabla', r).addEventListener('click', ev => this.clicTabla(ev));
    exportar($('#mv-csv', r), `kardex-${h.id.toLowerCase()}-${hoyISO()}.csv`, COLUMNAS.filter(c => c.titulo), () => this.ultimo.datos);
    if (puedeEscribir) this.prepararCaptura(r);
    this.buscar(1);
  },

  /* ---------------------------------------------------------------------
   *  Fila para teclear
   * -------------------------------------------------------------------*/
  async prepararCaptura(r) {
    const c = await catalogoKardex();
    // Lo mismo que se teclea en la columna Base: Id y «SEM» + Id.
    $('#f-bases', r).innerHTML = c.productos.filter(p => p.activo && p.idKardex)
      .flatMap(p => [`<option value="${esc(p.idKardex)}">${esc(p.nombre)}</option>`,
                     `<option value="SEM${esc(p.idKardex)}">${esc(p.nombre)} · sale de SEM</option>`]).join('');
    const forma = $('#mv-fila', r);
    const datos = () => ({
      base: $('#f-base', r).value.trim(), origen: $('#f-origen', r).value.trim() || null,
      bodega: $('#f-bodega', r).value.trim().toUpperCase(), maq: $('#f-maq', r).value.trim() || null,
      turno: $('#f-turno', r).value || null, trans: $('#f-trans', r).value, fecha: $('#f-fecha', r).value || null,
      pesoKg: $('#f-peso', r).value === '' ? null : Number($('#f-peso', r).value),
      certificado: $('#f-cert', r).value.trim() || null
    });
    const calc = $('#f-calc', r);
    let vez = 0, espera;
    const probar = () => {
      clearTimeout(espera);
      espera = setTimeout(async () => {
        const d = datos();
        if (!d.base || !d.bodega) { calc.innerHTML = '<span class="kx-calc__vacio">Escribe Base y Bodega: aquí aparece lo que el Excel calcula (código, descripción, origen y destino).</span>'; return; }
        const mia = ++vez;
        let v;
        try { v = await API.filaKardex(d, true); } catch (e) { if (mia === vez) calc.innerHTML = `<span class="kx-calc__error">${esc(e.message)}</span>`; return; }
        if (mia !== vez) return;
        const ruta = `${esc(v.origen || '—')}${v.origenCodigo ? ` <small>${esc(v.origenCodigo)}</small>` : ''} <span aria-hidden="true">→</span> ${esc(v.destino || '—')}${v.destinoCodigo ? ` <small>${esc(v.destinoCodigo)}</small>` : ''}`;
        calc.innerHTML = `
          <span class="kx-calc__dato"><small>Código</small><b>${esc(v.codigo || '—')}</b></span>
          <span class="kx-calc__dato kx-calc__dato--ancho"><small>Descripción</small><b>${esc(v.descripcion || '—')}</b> ${v.codigo ? etiquetaEtapa(v.codigo) : ''}</span>
          <span class="kx-calc__dato"><small>Origen → Destino</small><b>${ruta}</b></span>
          <span class="kx-calc__dato"><small>Se guarda como</small>${v.tipo ? etiquetaTipo(v.tipo) : '—'}</span>
          ${v.errores.length ? `<span class="kx-calc__error">${v.errores.map(esc).join(' · ')}</span>` : ''}
          ${v.avisos.length ? `<span class="kx-calc__aviso">${v.avisos.map(esc).join(' · ')}</span>` : ''}`;
      }, 250);
    };
    forma.addEventListener('input', probar);
    forma.addEventListener('change', probar);
    probar();
    forma.addEventListener('submit', async ev => {
      ev.preventDefault();
      const d = datos();
      if (!d.base) { $('#f-base', r).focus(); return aviso('Falta la Base', 'Escribe el Id del producto, como en el Excel (GALP10, SEMTRE14S…)', 'error'); }
      if (!d.bodega) { $('#f-bodega', r).focus(); return aviso('Falta la Bodega', 'SEM, DES, PT o la planta a la que sale', 'error'); }
      const boton = forma.querySelector('button[type="submit"]');
      boton.disabled = true;
      try {
        const m = await API.filaKardex(d);
        aviso('Fila agregada', `${m.tipo} · ${m.idKardex || m.codigoContable} · ${kg(m.pesoKg)} kg${m.certificado ? ' · cert. ' + m.certificado : ''}`, 'ok');
        // Se conservan Bodega, Trans, Turn, Maq y Fecha: la siguiente fila suele ser parecida.
        ['f-base', 'f-peso', 'f-cert', 'f-origen'].forEach(id => { $('#' + id, r).value = ''; });
        $('#f-base', r).focus();
        probar();
        Estado.emitir('kardex', m);
      } catch (e) {
        aviso('No se guardó la fila', e.message || 'Revisa los datos', 'error');
      } finally { boton.disabled = false; }
    });
  },

  async clicTabla(ev) {
    const borrar = ev.target.closest('[data-borrar]');
    if (borrar) {
      ev.stopPropagation();
      const m = this.ultimo.datos.find(x => String(x.id) === borrar.dataset.borrar);
      if (!m) return;
      const ok = await confirmar({
        titulo: 'Borrar esta fila',
        mensaje: `${base(m)} · ${m.tipo} · ${fechaCorta(m.fecha)} · ${kg(m.pesoKg)} kg${m.certificado ? ' · cert. ' + m.certificado : ''}`,
        detalleHTML: '<p>Se borra como en el Excel: desaparece del libro y de los saldos. Sólo queda anotado en la auditoría.</p>',
        textoAceptar: 'Borrar fila'
      });
      if (!ok) return;
      try {
        await API.eliminarMovimiento(m.id);
        aviso('Fila borrada', `${base(m)} · ${kg(m.pesoKg)} kg`, 'ok');
        Estado.emitir('kardex', m);
        this.buscar(this.pagina);
      } catch (e) { aviso('No se borró', e.message, 'error'); }
      return;
    }
    const cert = ev.target.closest('[data-cert]');
    if (cert) { ev.stopPropagation(); return verCertificado(cert.dataset.cert); }
    const fila = ev.target.closest('tr[data-id]');
    if (fila) verMovimiento(this.ultimo.datos.find(m => String(m.id) === fila.dataset.id));
  },

  filtros() {
    const r = this.raiz;
    const h = HOJAS.find(x => x.id === this.hoja);
    return {
      buscar: valor(r, 'mv-buscar'), tipo: valor(r, 'mv-tipo'), turno: valor(r, 'mv-turno'),
      desde: valor(r, 'mv-desde'), hasta: valor(r, 'mv-hasta'), seccion: h?.seccion || ''
    };
  },

  async buscar(pagina) {
    const r = this.raiz;
    if (!$('#mv-tabla', r)) return;
    let res;
    try {
      res = await API.movimientos({ ...this.filtros(), pagina, porPagina: POR_PAGINA });
    } catch (e) {
      return aviso('No se cargaron los movimientos', e.message, 'error');
    }
    this.pagina = pagina;
    this.ultimo = res;
    const { meta } = res;
    const porTipo = meta.porTipo || {};
    $('#mv-cifras', r).innerHTML = `
      <div><dt>Filas</dt><dd>${miles(meta.total)}</dd></div>
      ${Object.keys(TIPOS).filter(t => porTipo[t]).map(t => `
        <div><dt>${esc(t)} · ${esc(TIPOS[t].nombre)}</dt><dd>${kg(porTipo[t].kg, 0)}<small>kg</small></dd><dd class="kx-cifras__sub">${miles(porTipo[t].movimientos)} filas</dd></div>`).join('')}`;
    $('#mv-tabla', r).innerHTML = tabla(COLUMNAS,
      res.datos.map(m => ({ ...m, __attrs: `data-id="${m.id}" data-clic ${m.anuladoEn ? 'class="kx-anulado"' : ''}` })),
      { vacioTexto: 'Sin filas en este periodo. Usa «Nueva fila» o cambia las fechas.', clase: 'kx-libro' });
    montarIconos($('#mv-tabla', r));
    const desde = (pagina - 1) * POR_PAGINA;
    $('#mv-conteo', r).textContent = meta.total
      ? `${miles(desde + 1)}–${miles(desde + res.datos.length)} de ${miles(meta.total)} filas · ${kg(meta.kg, 0)} kg`
      : 'Sin filas';
    $('#mv-ant', r).disabled = pagina <= 1;
    $('#mv-sig', r).disabled = desde + res.datos.length >= meta.total;
  }
};

/* ============================================================================
 *  HOJA DES · desperdicio por producto y planta de origen
 * ==========================================================================*/

async function pintarDesperdicio(panel, ctx) {
  panel.innerHTML = `
    <div class="tarjeta">
      <div class="filtros">
        ${campoRango('ds', inicioDeMes(), hoyISO())}
        <button class="btn btn--linea" id="ds-csv"><i data-icono="file-down"></i> CSV</button>
      </div>
      <div id="ds-tabla"><p class="kx-pad">Calculando…</p></div>
      ${notas(['Suma lo que entró a la bodega de desperdicio (DES), por producto y por la planta que lo generó, como la hoja DES.'])}
    </div>`;
  montarIconos(panel);
  let columnas = [], filas = [];
  const n = v => v ? kg(v, 0) : '—';
  const cargar = async () => {
    let r;
    try { r = await API.desperdicio({ desde: valor(panel, 'ds-desde'), hasta: valor(panel, 'ds-hasta') }); }
    catch (e) { return falloCarga($('#ds-tabla', panel), e, cargar); }
    if (!ctx.vigente()) return;
    columnas = [
      { titulo: 'Código', valor: f => f.codigoContable || '' },
      { titulo: 'Descripción', clase: 'kx-texto', valor: f => f.producto },
      ...r.plantas.map(c => ({ titulo: c.titulo, num: true, valor: f => n(f.plantas[c.clave]), exportar: f => f.plantas[c.clave] || 0 })),
      { titulo: 'Total', num: true, valor: f => kg(f.total, 0), exportar: f => f.total, html: f => `<b>${kg(f.total, 0)}</b>` }
    ];
    filas = r.filas;
    $('#ds-tabla', panel).innerHTML = tabla(columnas, r.filas,
      { total: { codigoContable: '', producto: 'Total', plantas: r.totalPlantas, total: r.total }, vacioTexto: 'Sin desperdicio en el periodo' });
  };
  ['ds-desde', 'ds-hasta'].forEach(id => $('#' + id, panel).addEventListener('change', cargar));
  $('#ds-csv', panel).addEventListener('click', () => {
    if (filas.length) descargarCSV(filas, columnas.map(c => ({ titulo: c.titulo, valor: c.exportar || c.valor })), `kardex-des-${hoyISO()}.csv`);
  });
  await cargar();
}
