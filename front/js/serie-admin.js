import { API } from './api.js';
import { mensajeBascula } from './estado-bascula.js';
import { esc, aviso } from './ui.js';

export async function montarSerie(panel) {
  const caja = document.createElement('section');
  caja.className = 'tarjeta';
  panel.append(caja);
  try {
    const d = await API.diagnosticoSerie();
    if (!caja.isConnected) return;
    const c = d.configuracion;
    const campo = (nombre, etiqueta, tipo = 'text') => `<div class="campo"><label for="serie-${nombre}">${etiqueta}</label>
      <input id="serie-${nombre}" name="${nombre}" type="${tipo}" value="${esc(c[nombre])}" required></div>`;
    caja.innerHTML = `<div class="tarjeta__cabeza"><h3>Conexión del indicador · perfil provisional NO CONFIRMADO</h3></div>
      <div class="tarjeta__cuerpo">
      <p>Hiweight X10 · báscula de plataforma · capacidad 4600 kg · unidad kg · USB-RS232.</p>
      <p>Puertos detectados: <span data-puertos></span></p>
      <p>Adaptador recordado: <span data-adaptador></span></p>
      <p data-estado role="status" aria-live="polite"></p>
      <form><input type="hidden" name="adaptadorId" value="${esc(c.adaptadorId || '')}"><div class="rejilla rejilla--3">
        <div class="campo"><label for="serie-puerto">Puerto COM o AUTO</label><input id="serie-puerto" name="puerto" list="serie-puertos" value="${esc(c.puerto)}" required><datalist id="serie-puertos"></datalist><small>AUTO elige un único adaptador USB. Si hay varios, seleccione el correcto.</small></div>
        ${campo('baudios', 'Velocidad', 'number')}${campo('bits', 'Bits de datos (5–8)', 'number')}
        ${campo('paridad', 'Paridad: 0 ninguna, 1 impar, 2 par, 3 marca, 4 espacio', 'number')}
        ${campo('parada', 'Parada: 1 uno, 2 uno y medio, 3 dos', 'number')}
        <div class="campo"><label for="serie-flujo">Control de flujo</label><select name="flujo" id="serie-flujo">
        ${[[0,'Ninguno'],[17,'RTS/CTS'],[69632,'XON/XOFF']].map(([v,t]) => `<option value="${v}" ${c.flujo === v ? 'selected' : ''}>${t}</option>`).join('')}</select></div>
        <div class="campo"><label for="serie-terminador">Terminador</label><select id="serie-terminador" name="terminador">${['AUTO','CR','LF','CRLF'].map(v => `<option ${c.terminador === v ? 'selected' : ''}>${v}</option>`).join('')}</select></div>
        <div class="campo"><label for="serie-parser">Parser</label><select id="serie-parser" name="parser">${[['AUTO','Automático pasivo'],['ASCII','ASCII configurable'],['CSV_KG','CSV: estado, bruto, tara, kg'],['ESPACIOS_KG','ASCII separado por espacios'],['ETIQUETAS_KG','ASCII con etiquetas GROSS/TARE/UNIT']].map(([v,t]) => `<option value="${v}" ${c.parser === v ? 'selected' : ''}>${t}</option>`).join('')}</select></div>
        ${campo('unidad', 'Unidad (kg)')}${campo('estable', 'Código de estabilidad')}
        ${campo('esperaMs', 'Espera/silencio (500–30000 ms)', 'number')}${campo('reconexionMs', 'Reconexión (1000–60000 ms)', 'number')}
      </div>${campo('formato', 'Expresión de trama completa (grupos estado, bruto, tara y unidad)')}
      <p class="nota">No es el protocolo oficial Hiweight X10. Confirme formato, signo, unidades y estabilidad con el fabricante. No se envían comandos físicos.</p>
      <div class="acciones-forma"><button type="submit" class="btn btn--primario">Guardar y probar conexión</button></div></form>
      <div class="acciones-forma">
        <button class="btn btn--linea" data-accion="reconectar">Reintentar conexión</button>
        <button class="btn btn--linea" data-accion="desconectar">Desconectar</button>
        <button class="btn btn--linea" data-actualizar>Actualizar diagnóstico</button>
      </div><details><summary>Diagnóstico de las últimas 20 tramas y errores</summary><pre data-tramas style="white-space:pre-wrap;overflow-wrap:anywhere"></pre><pre data-errores style="white-space:pre-wrap;overflow-wrap:anywhere"></pre></details>
      </div>`;
    const pintar = datos => {
      const e = datos.estado;
      const [titulo, ayuda] = mensajeBascula(e);
      const dispositivos = datos.dispositivos || [];
      caja.querySelector('[data-puertos]').textContent = dispositivos.map(p => `${p.nombre} — ${p.descripcion}${p.usb ? ' (USB)' : ''}`).join('; ') || 'Ninguno';
      caja.querySelector('[data-adaptador]').textContent = datos.configuracion.adaptadorId || 'Se recordará al recibir datos compatibles, si Windows proporciona identificación';
      if (caja.querySelector('#serie-puerto').value.trim().toUpperCase() === datos.configuracion.puerto)
        caja.querySelector('input[name="adaptadorId"]').value = datos.configuracion.adaptadorId || '';
      const opciones = ['<option value="AUTO">Automático</option>', ...dispositivos.map(p => `<option value="${esc(p.nombre)}">${esc(p.descripcion)}</option>`)];
      caja.querySelector('#serie-puertos').innerHTML = opciones.join('');
      caja.querySelector('[data-estado]').textContent = `${titulo}. ${ayuda} Puerto utilizado: ${e.puerto || '—'}. Parser identificado: ${e.parserIdentificado || 'ninguno'}. Últimos bytes: ${e.ultimaTrama || '—'}. Última lectura válida: ${e.ultimaValida || '—'}. ${e.error || ''}`;
      caja.querySelector('[data-tramas]').textContent = (e.tramas || []).join('\n') || 'Sin tramas recibidas';
      caja.querySelector('[data-errores]').textContent = (e.errores || []).join('\n') || 'Sin errores recientes';
    };
    pintar(d);
    const actualizar = async () => {
      try { const datos = await API.diagnosticoSerie(); if (caja.isConnected) pintar(datos); }
      catch (e) { if (caja.isConnected) caja.querySelector('[data-estado]').textContent = e.message; }
    };
    caja.querySelector('form').addEventListener('submit', async ev => {
      ev.preventDefault();
      const datos = Object.fromEntries(new FormData(ev.currentTarget));
      datos.puerto = datos.puerto.trim().toUpperCase();
      if (datos.puerto !== c.puerto) datos.adaptadorId = null;
      else datos.adaptadorId = datos.adaptadorId || null;
      for (const k of ['baudios','bits','paridad','parada','flujo','esperaMs','reconexionMs']) datos[k] = Number(datos[k]);
      try { pintar(await API.configurarSerie(datos)); aviso('Configuración guardada', 'Prueba de conexión iniciada.'); }
      catch (e) { aviso('No se guardó', e.message, 'error'); }
    });
    caja.querySelectorAll('[data-accion]').forEach(b => b.addEventListener('click', async () => {
      try { await API.accionSerie(b.dataset.accion); await actualizar(); }
      catch (e) { aviso('No se pudo cambiar la conexión', e.message, 'error'); }
    }));
    caja.querySelector('[data-actualizar]').addEventListener('click', actualizar);
    const timer = setInterval(() => { if (!caja.isConnected) clearInterval(timer); else actualizar(); }, 2000);
  } catch (e) { caja.textContent = `No se pudo cargar la conexión serial: ${e.message}`; }
}
