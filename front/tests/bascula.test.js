import test from 'node:test';
import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';
import { registerHooks } from 'node:module';

// Las vistas importan sus hojas de estilo (Vite las empaqueta); en Node se ignoran.
registerHooks({
  load(url, contexto, siguiente) {
    if (url.endsWith('.css')) return { format: 'module', source: '', shortCircuit: true };
    return siguiente(url, contexto);
  }
});
import { mensajeBascula, estadoFisicoVisible } from '../js/estado-bascula.js';
import { descripcionOrigen } from '../js/origen-peso.js';

const elementos = new Map();
function nodo() { return { value: '', textContent: '', innerHTML: '', disabled: false, dataset: {}, style: {},
  classList: { toggle() {} }, focus() {}, addEventListener() {}, querySelectorAll() { return []; } }; }
globalThis.document = {
  createElement: nodo, getElementById: () => null,
  querySelector(s) { if (!elementos.has(s)) elementos.set(s, nodo()); return elementos.get(s); },
  querySelectorAll: () => []
};
globalThis.window = { matchMedia: () => ({ matches: true }), atob: globalThis.atob, btoa: globalThis.btoa };
const { VistaPesaje } = await import('../js/vista-pesaje.js');
const { Estado } = await import('../js/estado.js');
const { API } = await import('../js/api.js');
Estado.equipo = { codigo: 'BASC-01', modelo: 'Prueba', capacidad: 4600, division: 0.5 };
const vista = () => Object.assign(Object.create(VistaPesaje), {
  fuente: 'esperando', estadoFisico: { estado: 'DESCONECTADA' }, lectura: null, captura: null,
  socketConectado: false, eraEstable: false, animandoVisor: false
});
const lectura = () => ({ origen: 'conectada', lecturaId: 'id-servidor', ts: new Date().toISOString(),
  bruto: 1200, peso: 1200, tara: 0, unidad: 'kg', capacidad: 4600, division: 0.5, estable: true });

test('el WebSocket abierto no declara conexión física', () => {
  const v = vista();
  const anterior = API.conectarBascula;
  API.conectarBascula = (_recibir, estado) => { estado('conectada'); return {}; };
  try { v.conectarBascula(); assert.equal(v.fuente, 'esperando'); }
  finally { API.conectarBascula = anterior; }
});
test('lectura validada muestra físico y habilita captura, nunca comandos físicos', () => {
  const v = vista(); v.recibirLectura(lectura());
  assert.equal(v.fuente, 'conectada');
  assert.equal(document.querySelector('#estado-fisico-texto').textContent, 'Conectada');
  assert.equal(document.querySelector('#tecla-capturar').disabled, false);
  assert.equal(document.querySelector('#tecla-tara').disabled, true);
});
test('simulador backend no se convierte automáticamente en fuente física ni simulación local', () => {
  const v = vista(); v.recibirLectura({ ...lectura(), origen: 'simulador' });
  assert.equal(v.fuente, 'esperando'); assert.equal(v.lectura, null);
  assert.equal(document.querySelector('#estado-fisico-texto').textContent, 'Desconectada');
});

test('sin equipo: panel permanente, COM y captura deshabilitada desde la consulta inicial', async () => {
  const v = vista();
  const anterior = API.estadoSerie;
  API.estadoSerie = async () => ({ tipo: 'estado', estado: 'PUERTO_INEXISTENTE', estadoFisico: 'DESCONECTADA',
    puerto: 'COM3', capturaFisicaHabilitada: false, vigenciaMs: 3000 });
  try {
    await v.consultarEstadoFisico();
    assert.equal(document.querySelector('#estado-fisico-texto').textContent, 'Desconectada');
    assert.equal(document.querySelector('#estado-fisico-mensaje').textContent, 'La báscula no está conectada');
    assert.equal(document.querySelector('#estado-fisico-diagnostico').textContent, 'Conecta el cable de la báscula a la computadora');
    assert.doesNotMatch(document.querySelector('#estado-fisico-diagnostico').textContent, /COM3|parser|protocolo|bytes/);
    assert.equal(document.querySelector('#tecla-capturar').disabled, true);
    assert.equal(document.querySelector('#peso-vivo').textContent, '----.-');
  } finally { API.estadoSerie = anterior; }
});

test('los diagnósticos del panel son explícitos y nunca habilitan captura', () => {
  for (const [estado, titulo] of Object.entries({ PUERTO_OCUPADO: 'PUERTO COM OCUPADO',
    SIN_RESPUESTA: 'SIN RESPUESTA DEL INDICADOR', PROTOCOLO: 'PROTOCOLO NO RECONOCIDO',
    INTERRUMPIDA: 'BÁSCULA DESCONECTADA', SIMULACION: 'BÁSCULA DESCONECTADA' })) {
    const p = estadoFisicoVisible({ estado, puerto: 'COM3' });
    assert.equal(p.titulo, titulo); assert.equal(p.captura, false);
  }
});

test('el panel del trabajador no contiene información técnica ni diagnósticos ocultos', async () => {
  const html = await readFile(new URL('../app.html', import.meta.url), 'utf8');
  const panel = html.slice(html.indexOf('<section class="fuente" id="estado-bascula"'), html.indexOf('</section>', html.indexOf('id="estado-bascula"')));
  assert.match(panel, /Estado de la báscula/);
  assert.doesNotMatch(panel, /COM\d|RS-232|baud|parser|tramas|WebSocket|Información de conexión/i);
  for (const estado of ['PUERTO_INEXISTENTE','PUERTO_OCUPADO','PROTOCOLO','ADAPTADOR_DETECTADO','SELECCIONAR_PUERTO']) {
    const p = estadoFisicoVisible({ estado, puerto: 'COM9' });
    assert.ok(['Desconectada', 'Conectando', 'Necesita atención'].includes(p.tituloCliente));
    assert.doesNotMatch(p.mensajeCliente + p.ayudaCliente, /COM\d|RS-232|baud|parser|tramas|WebSocket/i);
    assert.equal(p.captura, false);
  }
});

test('WebSocket comunica datos físicos, estabilidad y pérdida sin recargar', () => {
  const v = vista(); const r = lectura();
  v.recibirLectura({ tipo: 'estado', estado: 'CONECTADA', puerto: 'COM4', lecturaFisica: r,
    ultimaValida: r.ts, capturaFisicaHabilitada: true, vigenciaMs: 3000 });
  assert.equal(document.querySelector('#estado-fisico-texto').textContent, 'Conectada');
  assert.equal(document.querySelector('#estado-fisico-mensaje').textContent, 'La báscula está lista para pesar');
  assert.equal(document.querySelector('#tecla-capturar').disabled, false);
  v.recibirLectura({ ...r, estable: false });
  assert.equal(document.querySelector('#estado-fisico-texto').textContent, 'Conectada');
  assert.match(document.querySelector('#estado-fisico-diagnostico').textContent, /Espera a que el peso/);
  assert.equal(document.querySelector('#tecla-capturar').disabled, true);
  v.recibirLectura({ tipo: 'estado', estado: 'INTERRUMPIDA', puerto: 'COM4', capturaFisicaHabilitada: false });
  assert.equal(document.querySelector('#estado-fisico-texto').textContent, 'Desconectada');
  assert.equal(document.querySelector('#tecla-capturar').disabled, true);
});

test('lectura caducada o simulada jamás hace aparecer báscula conectada', () => {
  for (const r of [{ ...lectura(), ts: new Date(Date.now() - 5000).toISOString() }, { ...lectura(), origen: 'simulador' }]) {
    const p = estadoFisicoVisible({ estado: 'CONECTADA', lecturaFisica: r, capturaFisicaHabilitada: true, vigenciaMs: 3000 });
    assert.equal(p.titulo, 'BÁSCULA DESCONECTADA'); assert.equal(p.captura, false);
  }
});

test('al vencer la lectura también se actualizan fuente, lateral y bloqueo de captura', () => {
  const v = vista(); v.recibirLectura(lectura());
  v.estadoFisico.lecturaFisica.ts = new Date(Date.now() - 10000).toISOString();
  v.vigilarEstadoFisico();
  assert.equal(v.fuente, 'esperando');
  assert.equal(document.querySelector('#estado-fisico-texto').textContent, 'Desconectada');
  assert.match(document.querySelector('#enlace-texto').textContent, /Desconectada/);
  assert.doesNotMatch(document.querySelector('#fuente-estado').textContent, /BÁSCULA CONECTADA/);
  assert.equal(document.querySelector('#tecla-capturar').disabled, true);
});

test('panel físico sigue visible y desconectado en manual o simulación local', () => {
  for (const fuente of ['manual', 'simulador']) {
    const v = vista(); v.fuente = fuente;
    v.recibirLectura({ tipo: 'estado', estado: 'PUERTO_INEXISTENTE', puerto: 'COM3', capturaFisicaHabilitada: false });
    assert.equal(v.fuente, fuente);
    assert.equal(document.querySelector('#estado-fisico-texto').textContent, 'Desconectada');
    assert.equal(document.querySelector('#tecla-capturar').disabled, true);
  }
});
test('fallo físico conserva formulario y bloquea nuevas capturas', () => {
  const v = vista(); v.recibirLectura(lectura());
  document.querySelector('#codigo-bobina').value = 'BOB-CONSERVAR';
  document.querySelector('#peso-bruto').value = '1200.0';
  v.recibirLectura({ tipo: 'estado', estado: 'PUERTO_OCUPADO', puerto: 'COM3' });
  assert.equal(v.fuente, 'esperando'); assert.equal(v.lectura, null);
  assert.equal(document.querySelector('#tecla-capturar').disabled, true);
  assert.equal(document.querySelector('#codigo-bobina').value, 'BOB-CONSERVAR');
  assert.equal(document.querySelector('#peso-bruto').value, '1200.0');
  assert.equal(document.querySelector('#estado-fisico-texto').textContent, 'Necesita atención');
  assert.match(document.querySelector('#estado-fisico-diagnostico').textContent, /Cierra otros programas/);
});
test('captura inestable o antigua se rechaza sin modificar el formulario', async () => {
  const v = vista();
  v.lectura = { ...lectura(), estable: false }; await v.capturar(); assert.equal(v.captura, null);
  v.lectura = { ...lectura(), ts: new Date(Date.now() - 10000).toISOString() };
  await v.capturar(); assert.equal(v.captura, null);
});

test('capturar espera confirmación del servidor y evita doble pulsación', async () => {
  const v = vista(); v.recibirLectura({ ...lectura(), tara: 10, peso: 1190 });
  const anterior = API.capturarLectura;
  let confirmar; let llamadas = 0;
  API.capturarLectura = () => { llamadas++; return new Promise(resolver => { confirmar = resolver; }); };
  try {
    const pendiente = v.capturar();
    assert.equal(v.captura, null); assert.equal(v.capturando, true);
    await v.capturar(); assert.equal(llamadas, 1);
    confirmar({ lectura: { ...lectura(), tara: 10, peso: 1190 }, venceEn: new Date(Date.now() + 120000).toISOString() });
    await pendiente;
    assert.equal(v.captura.origen, 'conectada'); assert.equal(v.captura.lecturaId, 'id-servidor');
    assert.ok(Date.parse(v.captura.venceEn) > Date.now());
    assert.equal(document.querySelector('#tara').value, '10.0');
    assert.equal(document.querySelector('#peso-bruto').value, '1200.0');
  } finally { API.capturarLectura = anterior; }
});

test('el formulario exige recapturar si cambia el peso real', async () => {
  const v = vista(); const r = lectura(); v.recibirLectura(r);
  const anterior = API.capturarLectura;
  API.capturarLectura = async () => ({ lectura: r, venceEn: new Date(Date.now() + 120000).toISOString() });
  try {
    await v.capturar(); assert.ok(v.captura);
    v.recibirLectura({ ...r, bruto: 1201, peso: 1201, lecturaId: 'otra-muestra' });
    assert.equal(v.captura, null);
    assert.match(document.querySelector('#folio-previo').textContent, /Vuelva a capturar/);
  } finally { API.capturarLectura = anterior; }
});

test('un fallo de captura no llena el formulario ni inventa una lectura', async () => {
  const v = vista(); v.recibirLectura(lectura());
  const anterior = API.capturarLectura;
  API.capturarLectura = async () => { throw new Error('Sin conexión'); };
  document.querySelector('#peso-bruto').value = '';
  try {
    await v.capturar(); assert.equal(v.captura, null);
    assert.equal(document.querySelector('#peso-bruto').value, '');
    assert.equal(v.capturando, false);
  } finally { API.capturarLectura = anterior; }
});
test('manual no se sobrescribe por lecturas físicas ni simuladas', () => {
  const v = vista(); v.fuente = 'manual'; v.recibirLectura(lectura());
  assert.equal(v.fuente, 'manual'); assert.equal(v.lectura, null);
});
test('todos los errores tienen título y orientación útil', () => {
  for (const estado of ['PUERTO_INEXISTENTE','PUERTO_OCUPADO','ACCESO_DENEGADO','SIN_RESPUESTA','PROTOCOLO','INTERRUMPIDA','ERROR']) {
    const [titulo, ayuda] = mensajeBascula({ estado, puerto: 'COM3' });
    assert.ok(titulo.length > 10); assert.ok(ayuda.length > 35);
    assert.doesNotMatch(titulo, /física conectada/);
  }
});
test('documentos distinguen físico verificado, manual, simulación e histórico', () => {
  assert.match(descripcionOrigen({ origenLectura: 'manual' }), /MANUAL/);
  assert.match(descripcionOrigen({ origenLectura: 'simulador' }), /SIMULACIÓN/);
  assert.match(descripcionOrigen({ origenLectura: 'conectada' }), /histórico/);
  assert.match(descripcionOrigen({ origenLectura: 'conectada', lecturaId: 'id' }), /validada por el servidor/);
});

test('certificado y ticket se generan con la declaración manual', async () => {
  const logo = await readFile(new URL('../public/logo-incasa.jpg', import.meta.url));
  const fetchAnterior = globalThis.fetch;
  globalThis.fetch = async () => new Response(logo, { headers: { 'Content-Type': 'image/jpeg' } });
  globalThis.FileReader = class {
    readAsDataURL(blob) {
      blob.arrayBuffer().then(bytes => { this.result = 'data:image/jpeg;base64,' + Buffer.from(bytes).toString('base64'); this.onload(); });
    }
  };
  const { construirCertificado, construirTicket, construirReporte } = await import('../js/reportes-pdf.js');
  const r = { folio: 'CP-PRUEBA', tipo: 'ENTRADA', pesoBruto: 1200, tara: 10, pesoNeto: 1190,
    origenLectura: 'manual', capturadoEn: new Date().toISOString(), operario: 'Prueba',
    bascula: 'BASC-01', modeloBascula: 'Equipo de prueba', capacidadKg: 4600, divisionKg: 0.5,
    produccion: 'PR-PRUEBA', producto: 'Clavos', materia: 'Acero', codigoBobina: 'BOB-PRUEBA' };
  try {
    for (const construir of [construirCertificado, construirTicket]) {
      const doc = await construir(r);
      assert.equal(doc.getNumberOfPages(), 1);
      assert.match(doc.output(), /CONTINGENCIA MANUAL/);
      assert.doesNotMatch(doc.output(), /certificada de la celda/);
    }
    const reporte = await construirReporte([r]);
    assert.ok(reporte.getNumberOfPages() >= 1);
    assert.match(reporte.output(), /CONTINGENCIA/);
    assert.match(reporte.output(), /MANUAL/);
  } finally { globalThis.fetch = fetchAnterior; delete globalThis.FileReader; }
});
