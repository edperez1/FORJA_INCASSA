export function descripcionOrigen(r) {
  if (r.origenLectura === 'simulador') return 'SIMULACIÓN: peso artificial, no físico.';
  if (r.origenLectura === 'manual') return 'CONTINGENCIA MANUAL: peso introducido por el operario.';
  if (r.lecturaId) return 'Lectura física validada por el servidor.';
  return 'Registro histórico: origen declarado sin verificación física identificada.';
}
