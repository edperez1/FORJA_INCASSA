/* ============================================================================
 *  INCASA · js/kardex-periodo.js
 *  ---------------------------------------------------------------------------
 *  Periodos del KARDEX (semana ISO lunes-domingo, mes, año) y la exportación
 *  con el formato exacto de la hoja «Movimientos» del Excel.
 *  ==========================================================================*/

import { API } from './api.js';
import { $, esc, aviso, abrirModal, miles } from './ui.js';
import { cabezaModal, pieModal, conCarga } from './kardex-comun.js';

const d2 = n => String(n).padStart(2, '0');
const iso = d => `${d.getFullYear()}-${d2(d.getMonth() + 1)}-${d2(d.getDate())}`;
const hoy = () => { const d = new Date(); d.setHours(12, 0, 0, 0); return d; };

/** Lunes de la semana ISO «2026-W47». */
function lunesDeSemana(anio, semana) {
  const cuatroEne = new Date(anio, 0, 4, 12);
  const dia = (cuatroEne.getDay() + 6) % 7;                  // 0 = lunes
  const lunes = new Date(cuatroEne);
  lunes.setDate(cuatroEne.getDate() - dia + (semana - 1) * 7);
  return lunes;
}

function semanaISO(d) {
  const t = new Date(d); t.setDate(t.getDate() + 3 - ((t.getDay() + 6) % 7));
  const enero4 = new Date(t.getFullYear(), 0, 4, 12);
  return { anio: t.getFullYear(), semana: 1 + Math.round(((t - enero4) / 864e5 - 3 + ((enero4.getDay() + 6) % 7)) / 7) };
}

/** { desde, hasta } (ISO) de un periodo. tipo: hoy | semana | mes | anio */
export function rangoDe(tipo, base = hoy()) {
  const d = new Date(base);
  if (tipo === 'semana') {
    const l = new Date(d); l.setDate(d.getDate() - ((d.getDay() + 6) % 7));
    const f = new Date(l); f.setDate(l.getDate() + 6);
    return { desde: iso(l), hasta: iso(f) };
  }
  if (tipo === 'mes') return { desde: iso(new Date(d.getFullYear(), d.getMonth(), 1)), hasta: iso(new Date(d.getFullYear(), d.getMonth() + 1, 0)) };
  if (tipo === 'anio') return { desde: `${d.getFullYear()}-01-01`, hasta: `${d.getFullYear()}-12-31` };
  return { desde: iso(d), hasta: iso(d) };
}

/** Botones rápidos «Hoy · Semana · Mes · Año» que llenan los campos Desde/Hasta. */
export function chipsPeriodo(prefijo) {
  return `
    <div class="kx-chips" role="group" aria-label="Periodo rápido" data-chips="${prefijo}">
      ${[['hoy', 'Hoy'], ['semana', 'Esta semana'], ['mes', 'Este mes'], ['anio', 'Este año']]
        .map(([v, t]) => `<button type="button" class="kx-chip" data-periodo="${v}">${t}</button>`).join('')}
    </div>`;
}

export function enlazarChips(raiz, prefijo, alCambiar) {
  const caja = raiz.querySelector(`[data-chips="${prefijo}"]`);
  if (!caja) return;
  const marcar = () => {
    const desde = $('#' + prefijo + '-desde', raiz).value, hasta = $('#' + prefijo + '-hasta', raiz).value;
    caja.querySelectorAll('[data-periodo]').forEach(b => {
      const r = rangoDe(b.dataset.periodo);
      b.classList.toggle('kx-chip--activo', r.desde === desde && r.hasta === hasta);
    });
  };
  caja.addEventListener('click', ev => {
    const b = ev.target.closest('[data-periodo]');
    if (!b) return;
    const r = rangoDe(b.dataset.periodo);
    $('#' + prefijo + '-desde', raiz).value = r.desde;
    $('#' + prefijo + '-hasta', raiz).value = r.hasta;
    marcar();
    alCambiar?.();
  });
  ['desde', 'hasta'].forEach(c => $('#' + prefijo + '-' + c, raiz)?.addEventListener('change', marcar));
  marcar();
}

const MESES = ['enero', 'febrero', 'marzo', 'abril', 'mayo', 'junio', 'julio', 'agosto', 'septiembre', 'octubre', 'noviembre', 'diciembre'];
const legible = s => { const [a, m, d] = s.split('-'); return `${+d} de ${MESES[+m - 1]} de ${a}`; };

/**
 * Modal: exportar los movimientos de una semana, un mes, un año o un rango
 * con el formato de la hoja «Movimientos» del KARDEX (columnas A:T).
 */
export function exportarFormatoKardex() {
  const h = hoy();
  const s = semanaISO(h);
  const mesActual = `${h.getFullYear()}-${d2(h.getMonth() + 1)}`;
  abrirModal({
    html: `
      ${cabezaModal({ icono: 'file-down', titulo: 'Exportar en formato KARDEX',
        texto: 'Mismas columnas que la hoja «Movimientos» del Excel (Base … Cert., Repite, Dif., Num). Se abre en Excel y se puede volver a importar.' })}
      <form class="kx-modal" novalidate>
        <div class="modal__cuerpo">
          <div class="kx-segmentos" role="radiogroup" aria-label="Periodo">
            ${[['semana', 'Semana'], ['mes', 'Mes'], ['anio', 'Año'], ['rango', 'Rango']].map(([v, t], i) => `
              <label class="kx-segmento"><input type="radio" name="ex-tipo" value="${v}" ${v === 'mes' ? 'checked' : ''}><span>${t}</span></label>`).join('')}
          </div>
          <div class="rejilla rejilla--2" style="margin-top:16px">
            <div class="campo" data-para="semana" hidden>
              <label for="ex-semana">Semana</label>
              <input id="ex-semana" type="week" value="${s.anio}-W${d2(s.semana)}">
            </div>
            <div class="campo" data-para="mes">
              <label for="ex-mes">Mes</label>
              <input id="ex-mes" type="month" value="${mesActual}">
            </div>
            <div class="campo" data-para="anio" hidden>
              <label for="ex-anio">Año</label>
              <input id="ex-anio" type="number" min="2000" max="2100" step="1" value="${h.getFullYear()}">
            </div>
            <div class="campo" data-para="rango" hidden>
              <label for="ex-desde">Desde</label>
              <input id="ex-desde" type="date" value="${rangoDe('mes').desde}">
            </div>
            <div class="campo" data-para="rango" hidden>
              <label for="ex-hasta">Hasta</label>
              <input id="ex-hasta" type="date" value="${rangoDe('mes').hasta}">
            </div>
          </div>
          <p class="kx-periodo-texto" id="ex-texto"></p>
        </div>
        ${pieModal('Descargar CSV', 'file-down')}
      </form>`,
    alMontar(caja, cerrar) {
      const tipo = () => caja.querySelector('input[name="ex-tipo"]:checked').value;
      const rango = () => {
        const t = tipo();
        if (t === 'semana') {
          const [a, w] = ($('#ex-semana', caja).value || '').split('-W').map(Number);
          if (!a || !w) return null;
          const l = lunesDeSemana(a, w), f = new Date(l); f.setDate(l.getDate() + 6);
          return { desde: iso(l), hasta: iso(f) };
        }
        if (t === 'mes') {
          const [a, m] = ($('#ex-mes', caja).value || '').split('-').map(Number);
          if (!a || !m) return null;
          return { desde: iso(new Date(a, m - 1, 1, 12)), hasta: iso(new Date(a, m, 0, 12)) };
        }
        if (t === 'anio') {
          const a = Number($('#ex-anio', caja).value);
          return a ? { desde: `${a}-01-01`, hasta: `${a}-12-31` } : null;
        }
        const desde = $('#ex-desde', caja).value, hasta = $('#ex-hasta', caja).value;
        return desde && hasta ? { desde, hasta } : null;
      };
      const pintar = () => {
        caja.querySelectorAll('[data-para]').forEach(c => { c.hidden = c.dataset.para !== tipo(); });
        const r = rango();
        $('#ex-texto', caja).innerHTML = r
          ? `Del <b>${esc(legible(r.desde))}</b> al <b>${esc(legible(r.hasta))}</b>`
          : 'Elige el periodo';
      };
      caja.addEventListener('input', pintar);
      caja.addEventListener('change', pintar);
      pintar();

      caja.querySelector('form').addEventListener('submit', async ev => {
        ev.preventDefault();
        const r = rango();
        if (!r) return aviso('Falta el periodo', 'Elige la semana, el mes, el año o el rango', 'error');
        if (r.hasta < r.desde) return aviso('Rango inválido', 'La fecha final es anterior a la inicial', 'error');
        const boton = caja.querySelector('button[type="submit"]');
        try {
          const { blob, nombre, movimientos } = await conCarga(boton, () => API.exportarKardex(r.desde, r.hasta));
          const a = document.createElement('a');
          a.href = URL.createObjectURL(blob);
          a.download = nombre;
          document.body.appendChild(a); a.click(); a.remove();
          setTimeout(() => URL.revokeObjectURL(a.href), 4000);
          aviso('Archivo listo', `${nombre} · ${miles(movimientos)} movimientos`, 'ok');
          cerrar();
        } catch (e) {
          aviso('No se exportó', e.message || 'Intenta de nuevo', 'error');
        }
      });
    }
  });
}
