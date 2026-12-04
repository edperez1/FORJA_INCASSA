/** Textos compartidos por Pesaje y diagnóstico; nunca inferir hardware del socket. */
export function mensajeBascula(e = {}) {
  const p = e.puerto || 'seleccionado';
  const mensajes = {
    CONECTADA: ['Báscula física conectada', 'Lecturas físicas válidas y recientes.'],
    INESTABLE: ['Esperando estabilización del peso', 'Espere a que la plataforma deje de oscilar.'],
    DESCONECTADA: ['Báscula desconectada', 'Revise cable, alimentación y configuración en Administración → Báscula.'],
    CONECTANDO: ['Conectando con báscula', 'Comprobando el puerto configurado.'],
    RECONECTANDO: ['Reconectando báscula', 'La conexión se restablecerá automáticamente.'],
    PUERTO_INEXISTENTE: ['Puerto COM no encontrado', `No se encontró ${p}. Revise el cable USB/serial y el Administrador de dispositivos; seleccione el puerto correcto en Administración → Báscula.`],
    PUERTO_OCUPADO: ['Puerto COM ocupado', `Cierre otros programas u otra instancia de INCASA que utilice ${p}. Verifique el puerto seleccionado e intente reconectar.`],
    ACCESO_DENEGADO: ['No se puede acceder al puerto COM', `Windows no permite abrir ${p}; también puede estar ocupado. Cierre otros programas y revise los permisos del dispositivo y el controlador.`],
    SIN_RESPUESTA: ['Báscula sin respuesta', 'El puerto abrió pero no hay lecturas válidas. Revise alimentación, cable, velocidad, paridad y transmisión continua del indicador.'],
    PROTOCOLO: ['Protocolo no reconocido', 'Se reciben datos incompatibles. Revise parser, terminador y parámetros seriales; consulte diagnóstico y protocolo del fabricante.'],
    INTERRUMPIDA: ['Comunicación interrumpida', 'Se perdió la comunicación. No se puede guardar un peso físico hasta restablecerla. Revise cable y alimentación; conserve el formulario y capture nuevamente.'],
    SIMULACION: ['MODO SIMULACIÓN — Peso no físico', 'Los datos artificiales no son lecturas del indicador.'],
    ERROR: ['Error de comunicación con báscula', 'Revise la configuración y el diagnóstico en Administración → Báscula.'],
    ADAPTADOR_DETECTADO: ['Adaptador USB-RS232 detectado', 'El adaptador está disponible; se esperan lecturas del indicador.'],
    SELECCIONAR_PUERTO: ['Seleccionar adaptador', 'Hay varios adaptadores; elija uno en Administración → Báscula.']
  };
  return mensajes[e.estado] || mensajes.DESCONECTADA;
}

/** El panel físico es independiente del modo manual/simulado y del transporte. */
export function estadoFisicoVisible(e = {}, ahora = Date.now()) {
  const lectura = e.lecturaFisica;
  const vigencia = Number(e.vigenciaMs) > 0 ? Number(e.vigenciaMs) : 3000;
  const edad = ahora - Date.parse(lectura?.ts);
  const valida = ['CONECTADA', 'INESTABLE'].includes(e.estado)
    && lectura?.origen === 'conectada' && Boolean(lectura.lecturaId)
    && lectura.unidad === 'kg' && Number.isFinite(lectura.bruto) && Number.isFinite(lectura.peso)
    && edad >= -vigencia && edad <= vigencia;
  let titulo = 'BÁSCULA DESCONECTADA';
  const titulos = {
    CONECTANDO: 'CONECTANDO CON BÁSCULA', RECONECTANDO: 'RECONECTANDO BÁSCULA',
    PUERTO_OCUPADO: 'PUERTO COM OCUPADO', SIN_RESPUESTA: 'SIN RESPUESTA DEL INDICADOR',
    PROTOCOLO: 'PROTOCOLO NO RECONOCIDO', ACCESO_DENEGADO: 'ERROR DE ACCESO AL PUERTO COM',
    ERROR: 'ERROR DE COMUNICACIÓN CON BÁSCULA'
  };
  if (valida) titulo = 'BÁSCULA CONECTADA';
  else if (titulos[e.estado]) titulo = titulos[e.estado];
  const [diagnostico, ayuda] = mensajeBascula(e);
  return {
    titulo, puerto: e.puerto || 'Consultando…',
    ultima: e.ultimaValida ? new Date(e.ultimaValida).toLocaleString('es-NI') : 'Sin lecturas físicas',
    captura: valida && lectura.estable && e.capturaFisicaHabilitada === true,
    peso: valida ? `${lectura.peso.toFixed(1)} kg · ${lectura.estable ? 'ESTABLE' : 'INESTABLE'}` : 'Sin lectura física vigente',
    diagnostico: !valida && ['CONECTADA', 'INESTABLE'].includes(e.estado)
      ? 'COMUNICACIÓN INTERRUMPIDA. No hay una lectura física válida y vigente. Espere la reconexión.'
      : `${diagnostico.toLocaleUpperCase('es')} — ${ayuda}`,
    ...perfilOperario(e.estado, valida, lectura)
  };
}

function perfilOperario(estado, valida, lectura) {
  if (valida) return { tituloCliente: 'Conectada',
    mensajeCliente: lectura.estable ? 'La báscula está lista para pesar' : 'La báscula está conectada',
    ayudaCliente: lectura.estable ? 'Comprueba el peso y pulsa Capturar peso' : 'Espera a que el peso deje de moverse' };
  if (['CONECTANDO', 'RECONECTANDO', 'ADAPTADOR_DETECTADO'].includes(estado)) return {
    tituloCliente: 'Conectando', mensajeCliente: 'Estamos estableciendo conexión con la báscula', ayudaCliente: 'Espera un momento' };
  const errores = {
    PUERTO_OCUPADO: ['No se puede utilizar la conexión de la báscula', 'Cierra otros programas que puedan estar usándola'],
    ACCESO_DENEGADO: ['No se puede utilizar la conexión de la báscula', 'Cierra otros programas o solicita ayuda al administrador'],
    SIN_RESPUESTA: ['La báscula no responde', 'Revisa que esté encendida y que el cable esté bien conectado'],
    PROTOCOLO: ['Se detectó la báscula, pero no se pueden leer sus datos', 'Solicita ayuda al administrador'],
    ERROR: ['No podemos comunicarnos con la báscula', 'Revisa el cable o solicita ayuda al administrador'],
    SELECCIONAR_PUERTO: ['Es necesario revisar la conexión de la báscula', 'Solicita ayuda al administrador']
  };
  if (errores[estado]) return { tituloCliente: 'Necesita atención', mensajeCliente: errores[estado][0], ayudaCliente: errores[estado][1] };
  return { tituloCliente: 'Desconectada', mensajeCliente: 'La báscula no está conectada', ayudaCliente: 'Conecta el cable de la báscula a la computadora' };
}
