/* ============================================================================
 *  INCASA · js/pesaje-kardex.js
 *  ---------------------------------------------------------------------------
 *  Bloque «KARDEX» del formulario de pesaje. Cada pesada puede quedar
 *  registrada en el KARDEX en la misma operación (el servidor guarda pesaje
 *  y movimiento juntos o ninguno):
 *
 *    · Salida · producto → E  producción de la planta a SEM (lleva turno A/B,
 *                             máquina y el certificado de la bobina producida)
 *                          DES desperdicio a la bodega DES
 *                          T   producto terminado a PT
 *    · Entrada · bobina  → S  salida de SEM a la planta por el certificado
 *                             (el código de bobina es el número de certificado)
 *
 *  El turno elegido se recuerda en esta terminal: el operario no lo cambia en
 *  cada pesada.
 *  ==========================================================================*/

import { $, esc } from './ui.js';
import { catalogoKardex, centrosDe, opcionesCentros, centro } from './kardex-comun.js';

const CLAVE_TURNO = 'incasa.kardex.turno';
let catalogo = null;

const TIPOS_SALIDA = [
  ['E', 'E · Producción (entra a bodega SEM)'],
  ['DES', 'DES · Desperdicio'],
  ['T', 'T · Producto terminado (a PT)']
];

const porAbreviatura = a => centrosDe().find(c => c.abreviatura === a)?.id || '';

/** Carga el catálogo del KARDEX; sin él el bloque no se muestra. */
export async function prepararKardexPesaje() {
  try { catalogo = await catalogoKardex(); } catch { catalogo = null; }
  return !!catalogo;
}

function turnoGuardado() {
  try { return localStorage.getItem(CLAVE_TURNO) || ''; } catch { return ''; }
}

/** Pinta (o repinta) el bloque según el tipo de pesaje y la producción elegida. */
export function pintarKardexPesaje(tipoPesaje, produccion) {
  const caja = $('#kardex-pesaje');
  if (!caja) return;
  if (!catalogo) { caja.hidden = true; caja.innerHTML = ''; return; }
  caja.hidden = false;

  const salida = tipoPesaje === 'SALIDA';
  const marcado = $('#pk-registrar') ? $('#pk-registrar').checked : true;
  const tipoPrevio = $('#pk-tipo')?.value;
  const tipo = salida ? (['E', 'DES', 'T'].includes(tipoPrevio) ? tipoPrevio : 'E') : 'S';

  // La planta de la producción, si es un centro del KARDEX.
  const planta = produccion?.areaProcesoId && centro(produccion.areaProcesoId)?.abreviatura
    ? produccion.areaProcesoId : '';
  const origenes = salida ? centrosDe('PLANTA', 'ORIGEN') : centrosDe('BODEGA');
  const origen = salida ? planta : porAbreviatura('SEM');

  caja.innerHTML = `
    <div class="separador"><span class="rotulo">KARDEX</span></div>
    <label class="pk-registrar">
      <input type="checkbox" id="pk-registrar" ${marcado ? 'checked' : ''}>
      <span><b>Registrar este pesaje en el KARDEX</b>
        <small>${salida
          ? 'Se anota como movimiento de la planta con su turno, máquina y certificado.'
          : 'Se anota la salida de la bobina de la bodega a la planta, por su certificado (el código de bobina).'}</small></span>
    </label>
    <div class="rejilla rejilla--3" id="pk-campos" ${marcado ? '' : 'hidden'}>
      <div class="campo">
        <label for="pk-tipo">Movimiento</label>
        <select id="pk-tipo" ${salida ? '' : 'disabled'}>
          ${salida
            ? TIPOS_SALIDA.map(([v, t]) => `<option value="${v}" ${v === tipo ? 'selected' : ''}>${esc(t)}</option>`).join('')
            : '<option value="S" selected>S · Salida de bodega a la planta</option>'}
        </select>
      </div>
      <div class="campo">
        <label for="pk-turno">Turno <span class="obligatorio" id="pk-turno-ob" aria-hidden="true">*</span></label>
        <select id="pk-turno">
          <option value="">—</option>
          ${['A', 'B'].map(t => `<option value="${t}" ${t === turnoGuardado() ? 'selected' : ''}>Turno ${t}</option>`).join('')}
        </select>
      </div>
      <div class="campo">
        <label for="pk-maquina">Máquina <small>(opcional)</small></label>
        <select id="pk-maquina"></select>
      </div>
      <div class="campo">
        <label for="pk-origen">Origen</label>
        <select id="pk-origen">${opcionesCentros(origenes, origen)}</select>
      </div>
      <div class="campo">
        <label for="pk-destino">Destino</label>
        <select id="pk-destino"></select>
      </div>
      <div class="campo" id="pk-campo-cert">
        <label for="pk-cert">Certificado de la bobina <small>(opcional)</small></label>
        <input id="pk-cert" type="text" maxlength="20" inputmode="numeric" autocomplete="off" placeholder="Nº de la etiqueta">
      </div>
    </div>`;

  const ajustar = () => {
    const t = $('#pk-tipo').value;
    const o = centro($('#pk-origen').value);
    // Destino natural del tipo.
    let destinos, natural;
    if (!salida) { destinos = centrosDe('PLANTA', 'CONSUMO', 'DESTINO'); natural = planta; }
    else if (t === 'DES') { destinos = centrosDe('BODEGA').filter(c => c.abreviatura === 'DES'); natural = porAbreviatura('DES'); }
    else { destinos = centrosDe('BODEGA'); natural = porAbreviatura(t === 'T' ? 'PT' : 'SEM'); }
    const actual = $('#pk-destino').value;
    const elegido = destinos.some(c => String(c.id) === actual) ? actual : natural;
    $('#pk-destino').innerHTML = opcionesCentros(destinos, elegido);

    const maquinas = (catalogo.maquinas || []).filter(m => m.activa && o && m.areaId === o.id);
    const mq = $('#pk-maquina').value;
    $('#pk-maquina').innerHTML = `<option value="">${maquinas.length ? '—' : 'Sin máquinas en este origen'}</option>` +
      maquinas.map(m => `<option value="${m.id}" ${String(m.id) === mq ? 'selected' : ''}>${esc(m.codigo)}</option>`).join('');
    $('#pk-maquina').disabled = !maquinas.length;

    $('#pk-campo-cert').hidden = !(salida && t === 'E');
    $('#pk-turno-ob').hidden = !turnoObligatorio();
  };

  caja.onchange = ev => {
    const id = ev.target.id;
    if (id === 'pk-registrar') { $('#pk-campos').hidden = !ev.target.checked; return; }
    if (id === 'pk-turno') { try { localStorage.setItem(CLAVE_TURNO, ev.target.value); } catch { /* */ } }
    if (id === 'pk-tipo' || id === 'pk-origen') ajustar();
  };
  ajustar();
}

/** Entrada de producción desde planta: el turno es obligatorio (como en el servidor). */
function turnoObligatorio() {
  const o = centro($('#pk-origen')?.value);
  return $('#pk-tipo')?.value === 'E' && o?.clase === 'PLANTA';
}

/**
 * Lo que viaja en `pesaje.kardex`, o null si no se registra.
 * Devuelve { error, campo } si falta algo que el servidor rechazaría.
 */
export function leerKardexPesaje() {
  const caja = $('#kardex-pesaje');
  if (!caja || caja.hidden || !$('#pk-registrar')?.checked) return null;
  const num = id => ($('#' + id).value ? Number($('#' + id).value) : null);
  const datos = {
    tipo: $('#pk-tipo').value,
    origenId: num('pk-origen'),
    destinoId: num('pk-destino'),
    turno: $('#pk-turno').value || null,
    maquinaId: num('pk-maquina'),
    certificado: $('#pk-campo-cert').hidden ? null : ($('#pk-cert').value.trim() || null)
  };
  if (!datos.origenId) return { error: 'Elige el origen del movimiento del KARDEX', campo: 'pk-origen' };
  if (!datos.destinoId) return { error: 'Elige el destino del movimiento del KARDEX', campo: 'pk-destino' };
  if (!datos.turno && turnoObligatorio()) return { error: 'Indica el turno (A o B): la producción de planta se reporta por turno', campo: 'pk-turno' };
  return { datos };
}

/** Campos del servidor → ids del bloque, para marcar errores. */
export const CAMPOS_KARDEX = {
  'kardex.tipo': 'pk-tipo', turno: 'pk-turno', origenId: 'pk-origen', destinoId: 'pk-destino',
  maquinaId: 'pk-maquina', certificado: 'pk-cert'
};

/** Tras guardar: limpia sólo el certificado (turno, tipo y máquina se conservan). */
export function limpiarKardexPesaje() {
  if ($('#pk-cert')) $('#pk-cert').value = '';
}
