/* ============================================================================
 *  INCASA · js/vista-movimientos.js
 *  ---------------------------------------------------------------------------
 *  Libro de movimientos del KARDEX (la hoja «Movimientos» del Excel, pero con
 *  filtros, búsqueda y reglas). Registrar, consultar, corregir y anular.
 *  ==========================================================================*/

import { API } from './api.js';
import { Estado } from './estado.js';
import { montarIconos } from './iconos.js';
import { $, esc, aviso, puede, hoyISO, miles } from './ui.js';
import {
  catalogoKardex, centrosDe, opcionesCentros, kg, fechaCorta, TIPOS, etiquetaTipo, tabla, campoRango,
  inicioDeMes, valor, exportar, cargando, falloCarga, etapa, etiquetaEtapa
} from './kardex-comun.js';
import { registrarMovimiento, verMovimiento, verCertificado, registrarCertificado } from './kardex-modales.js';
import { chipsPeriodo, enlazarChips, exportarFormatoKardex } from './kardex-periodo.js';

const POR_PAGINA = 100;

const COLUMNAS = [
  { titulo: 'Fecha', valor: m => fechaCorta(m.fecha) },
  { titulo: 'Tipo', valor: m => m.tipo, html: m => etiquetaTipo(m.tipo) },
  { titulo: 'Producto', clase: 'kx-texto', valor: m => `${m.codigoContable || ''} ${m.producto}`,
    html: m => `${esc(m.producto)}<span class="kx-sub">${esc(m.codigoContable || '')}${m.idKardex ? ' · ' + esc(m.idKardex) : ''}</span>` },
  { titulo: 'Etapa', valor: m => etapa(m.codigoContable)?.nombre || '', html: m => etiquetaEtapa(m.codigoContable) },
  { titulo: 'Origen', valor: m => m.origen || '—' },
  { titulo: 'Destino', valor: m => m.destino || '—' },
  { titulo: 'Certificado', valor: m => m.certificado || '',
    html: m => m.certificado ? `<button type="button" class="btn btn--fantasma btn--sm" data-cert="${esc(m.certificado)}">${esc(m.certificado)}</button>` : '—' },
  { titulo: 'Turno', valor: m => m.turno || '' },
  { titulo: 'Máq.', valor: m => m.maquina || '' },
  { titulo: 'kg', num: true, valor: m => kg(m.pesoKg), exportar: m => m.pesoKg },
  { titulo: 'Documento', valor: m => m.documento || '' }
];

export const VistaMovimientos = {
  raiz: null,
  pagina: 1,
  ultimo: { datos: [], meta: {} },

  async montar(raiz) {
    this.raiz = raiz;
    cargando(raiz, 'Cargando el KARDEX…');
    try { await catalogoKardex(); }
    catch (e) { return falloCarga(raiz, e, () => this.montar(raiz)); }

    raiz.innerHTML = `
      <div class="encabezado-vista">
        <div>
          <p class="rotulo">KARDEX · libro de movimientos</p>
          <h2>Movimientos</h2>
        </div>
        <div class="acciones">
          <button class="btn btn--linea" id="mv-kardex" title="Mismas columnas que la hoja Movimientos del Excel">
            <i data-icono="file-down"></i> Exportar formato KARDEX</button>
          ${puede('REGISTRAR_MOVIMIENTOS') ? `
            <button class="btn btn--linea" id="mv-cert"><i data-icono="file-check"></i> Registrar certificado</button>
            <button class="btn btn--primario" id="mv-nuevo"><i data-icono="plus"></i> Registrar movimiento</button>` : ''}
        </div>
      </div>

      <dl class="kx-cifras" id="mv-cifras"></dl>

      <div class="tarjeta">
        ${chipsPeriodo('mv')}
        <div class="filtros kx-filtros-compactos">
          <div class="campo" style="flex:2 1 220px">
            <label for="mv-buscar">Buscar</label>
            <div class="campo__control">
              <i data-icono="search"></i>
              <input id="mv-buscar" type="search" placeholder="Producto, código, certificado, documento…">
            </div>
          </div>
          <div class="campo">
            <label for="mv-tipo">Tipo</label>
            <select id="mv-tipo">
              <option value="">Todos</option>
              ${Object.entries(TIPOS).map(([k, t]) => `<option value="${k}">${k} · ${esc(t.nombre)}</option>`).join('')}
            </select>
          </div>
          <div class="campo">
            <label for="mv-centro">Centro</label>
            <select id="mv-centro">${opcionesCentros(centrosDe(), '', 'Todos')}</select>
          </div>
          <div class="campo">
            <label for="mv-turno">Turno</label>
            <select id="mv-turno"><option value="">Todos</option><option value="A">Turno A</option><option value="B">Turno B</option><option value="-">Sin turno</option></select>
          </div>
          ${campoRango('mv', inicioDeMes(), hoyISO())}
          <div class="campo">
            <label for="mv-ver">Mostrar</label>
            <select id="mv-ver"><option value="">Vigentes</option><option value="1">Anulados</option></select>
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
    montarIconos(raiz);

    $('#mv-nuevo', raiz)?.addEventListener('click', () => registrarMovimiento());
    $('#mv-kardex', raiz).addEventListener('click', () => exportarFormatoKardex());
    enlazarChips(raiz, 'mv', () => this.buscar(1));
    $('#mv-cert', raiz)?.addEventListener('click', () => registrarCertificado());
    let espera;
    $('#mv-buscar', raiz).addEventListener('input', () => { clearTimeout(espera); espera = setTimeout(() => this.buscar(1), 350); });
    ['mv-tipo', 'mv-centro', 'mv-turno', 'mv-desde', 'mv-hasta', 'mv-ver'].forEach(id =>
      $('#' + id, raiz).addEventListener('change', () => this.buscar(1)));
    $('#mv-ant', raiz).addEventListener('click', () => this.pagina > 1 && this.buscar(this.pagina - 1));
    $('#mv-sig', raiz).addEventListener('click', () => this.buscar(this.pagina + 1));
    $('#mv-tabla', raiz).addEventListener('click', ev => {
      const cert = ev.target.closest('[data-cert]');
      if (cert) { ev.stopPropagation(); return verCertificado(cert.dataset.cert); }
      const fila = ev.target.closest('tr[data-id]');
      if (fila) verMovimiento(this.ultimo.datos.find(m => String(m.id) === fila.dataset.id));
    });
    exportar($('#mv-csv', raiz), `kardex-movimientos-${hoyISO()}.csv`, COLUMNAS, () => this.ultimo.datos);

    Estado.on('kardex', () => { if (this.raiz?.isConnected && !this.raiz.hidden) this.buscar(this.pagina); });
    this.buscar(1);
  },

  alMostrar() { if (this.raiz?.childElementCount) this.buscar(this.pagina); },

  filtros() {
    const r = this.raiz;
    return {
      buscar: valor(r, 'mv-buscar'), tipo: valor(r, 'mv-tipo'), areaId: valor(r, 'mv-centro'),
      turno: valor(r, 'mv-turno'), desde: valor(r, 'mv-desde'), hasta: valor(r, 'mv-hasta'),
      anulados: valor(r, 'mv-ver') ? 'true' : ''
    };
  },

  async buscar(pagina) {
    const r = this.raiz;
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
      <div><dt>Movimientos</dt><dd>${miles(meta.total)}</dd></div>
      ${Object.keys(TIPOS).filter(t => porTipo[t]).map(t => `
        <div><dt>${esc(TIPOS[t].nombre)}</dt><dd>${kg(porTipo[t].kg, 0)}<small>kg</small></dd><dd class="kx-cifras__sub">${miles(porTipo[t].movimientos)} movimientos</dd></div>`).join('')}`;
    $('#mv-tabla', r).innerHTML = tabla(COLUMNAS,
      res.datos.map(m => ({ ...m, __attrs: `data-id="${m.id}" data-clic ${m.anuladoEn ? 'class="kx-anulado"' : ''}` })),
      { vacioTexto: 'No hay movimientos con estos filtros' });
    montarIconos($('#mv-tabla', r));
    const desde = (pagina - 1) * POR_PAGINA;
    $('#mv-conteo', r).textContent = meta.total
      ? `${miles(desde + 1)}–${miles(desde + res.datos.length)} de ${miles(meta.total)} · ${kg(meta.kg, 0)} kg`
      : 'Sin movimientos';
    $('#mv-ant', r).disabled = pagina <= 1;
    $('#mv-sig', r).disabled = desde + res.datos.length >= meta.total;
  }
};
