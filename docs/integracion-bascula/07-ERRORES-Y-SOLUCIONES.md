# Errores y soluciones

Los avisos aparecen en Pesaje en Vivo, dentro de la caja existente «Fuente de lectura». Se mantienen mientras exista el problema. No es necesario abrir la consola Java para interpretarlos.

| Aviso | Qué revisar |
|---|---|
| Báscula desconectada | Conecte cable y alimentación; un administrador puede reconectar. |
| Conectando con báscula | Espere la apertura del COM. Tener un puerto abierto todavía no prueba una lectura física. |
| Reconectando báscula | Espere el reintento automático o utilice la acción autorizada. |
| Puerto COM no encontrado | Revise USB/serial y Administrador de dispositivos. Seleccione el COM correcto en Administración → Báscula. |
| Puerto COM ocupado | Cierre programas del fabricante, terminales seriales u otra instancia de INCASA que utilice ese puerto. No termine procesos desconocidos. |
| No se puede acceder al puerto COM | Puede deberse a permisos, controlador o un puerto ocupado. Cierre otros programas y consulte al responsable del equipo; el código 5 de Windows no distingue todas estas causas. |
| Báscula sin respuesta | El puerto abrió sin lecturas válidas: revise encendido, cable, transmisión continua, baudios y paridad. |
| Protocolo no reconocido | Revise formato, terminador, unidad y parámetros. Un técnico puede consultar tramas o bytes HEX en diagnóstico. No acepte cualquier número como peso. |
| Comunicación interrumpida | Se perdió la señal o la lectura venció. Conserve el formulario, recupere la conexión y capture un peso nuevo. |
| Esperando estabilización del peso | Espere sin mover la carga. No se permite capturar peso inestable. |
| MODO SIMULACIÓN — Peso no físico | Está viendo pesos artificiales; no indican conexión del equipo. |
| Error de comunicación con báscula | Revise el diagnóstico y los logs con soporte técnico. No se afirma una causa específica sin evidencia. |

## Reintentos

El lector espera inicialmente 5 segundos entre intentos fallidos. La espera se configura en Administración y no se reintenta cada 100 ms. Los estados se actualizan sin producir notificaciones emergentes repetidas. Solo quien tenga GESTIONAR_CATALOGOS puede utilizar reconectar, desconectar y cambiar parámetros; un operario puede seguir trabajando con sus funciones autorizadas.

## «Captura física no válida, vencida o ya utilizada»

No se ha guardado ese pesaje. Espere una lectura estable, vuelva a capturar y guarde dentro de la vigencia configurada. También se exige recapturar si otra terminal utilizó una muestra, cambió la configuración, hubo movimiento o se perdió la señal. El formulario conserva producción, bobina y observaciones.

## INCASA no abre

Si Java, JAR, SQL Server o el puerto HTTP tienen un problema, revise el mensaje del iniciador y `logs/`. La báscula desconectada no debe impedir el arranque. No cambie contraseñas, permisos globales ni desactive la seguridad de Windows para corregir un error del COM.
