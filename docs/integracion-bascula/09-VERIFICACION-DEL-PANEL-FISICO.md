# Verificación del panel físico — 29 de octubre de 2026

## Dónde verlo

Archivo fuente exacto: `front/app.html`, elemento `id="estado-bascula"`. Lógica: `front/js/vista-pesaje.js` y `front/js/estado-bascula.js`. Se encuentra en la pantalla existente **Pesaje en Vivo**, dentro del cabezal de báscula, antes de Fuente de lectura. Ruta normal: `http://localhost:8080/app.html`, después de iniciar sesión y seleccionar Pesaje en vivo.

El estado inicial incluido en el propio HTML es **BÁSCULA DESCONECTADA** y la captura física comienza **DESHABILITADA**. El panel no se oculta al cambiar a simulación o contingencia.

## Evidencia sin hardware, con lector real

Se inició el JAR compilado, no Vite ni los archivos fuente, en `127.0.0.1:18080`. Se utilizó una base H2 efímera cargada externamente para no acceder a SQL Server de planta. El lector fue `PuertoSerie.Real` de jSerialComm, sin adaptador simulado. La simulación backend se deshabilitó expresamente.

La enumeración real no encontró puertos COM. El intento de abrir COM3 produjo `PUERTO_INEXISTENTE`. El endpoint autenticado `/api/bascula/serie/estado` informó:

```json
{
  "tipo": "estado",
  "estado": "PUERTO_INEXISTENTE",
  "puerto": "COM3",
  "estadoFisico": "DESCONECTADA",
  "capturaFisicaHabilitada": false,
  "vigenciaMs": 3000
}
```

`estado` conserva el diagnóstico detallado; `estadoFisico` indica si realmente hay una báscula comunicándose. Una conexión física solo se afirma cuando existe una lectura interpretada, con origen `conectada`, unidad kg y vigencia válida. Las lecturas inestables pueden confirmar comunicación física, pero mantienen la captura deshabilitada.

Evidencias guardadas:

- `evidencia-estado-sin-hardware.json`: respuesta real, sin token ni credenciales.
- `evidencia-panel-sin-hardware.jpg`: navegador mostrando el panel servido por el JAR.
- `evidencia-empaquetado.json`: SHA-256 del artefacto, bundle servido y comprobaciones HTTP contra el contenido del JAR.

Se comprobó en navegador: panel visible, «BÁSCULA DESCONECTADA», COM3, sin lecturas físicas, captura deshabilitada, visor `----.-` y botón Capturar peso deshabilitado. No se encontraron errores de consola. Se activó y detuvo la simulación local: el panel físico siguió desconectado y la captura física deshabilitada.

La página `/app.html` fue obtenida por HTTP del JAR e incluye el panel. Los endpoints de catálogos, producciones y pesajes respondieron 200 con la sesión de prueba. La base y la cuenta usadas en esta comprobación son temporales; no se crearon cuentas de planta ni se registraron pesajes reales.

Se compararon además el HTML y el JavaScript obtenidos por HTTP con sus entradas dentro del ZIP/JAR: deben coincidir exactamente. Durante la verificación se detectó que el navegador reutilizaba un HTML anterior por la fecha fija de los JAR reproducibles. Se añadió `config/FrontendController.java`, que sirve `/`, `/index.html` y `/app.html` con `Cache-Control: no-store`, sin una fecha que permita responder 304 con un manifiesto antiguo. Los bundles con hash mantienen su servicio estático habitual. Esta corrección asegura que la página elige el JavaScript incluido en el JAR actual.

Pruebas automatizadas finales: 35 backend y 15 frontend, sin fallos. Incluyen el caso de caché y la invalidación de mensajes de conexión caducados en el panel, la fuente y la barra lateral.

La última revisión visual confirmó explícitamente que el navegador cargó `/assets/panel-juGwVvtv.js`, el bundle del JAR final. Para excluir una entrada antigua de caché del navegador de verificación se abrió `/app.html?verificacion=panel-final-20261029`. El panel está en la misma ruta `/app.html`; el parámetro solo identifica la comprobación. La instancia local de prueba y su pestaña se cerraron al finalizar.

## Cómo comprobar el backend en su instalación

1. Inicie INCASA con `Iniciar-INCASA.bat` e ingrese con una cuenta con permiso PESAR.
2. Abra Pesaje en Vivo.
3. En las herramientas del navegador (F12), abra Red y filtre `bascula/serie/estado`. Se consulta al entrar y periódicamente, sin recarga manual.
4. Abra la respuesta JSON: ahora se espera `estadoFisico: "DESCONECTADA"`, `capturaFisicaHabilitada: false` y ausencia de `lecturaFisica`. El diagnóstico dependerá del puerto configurado y de los dispositivos presentes; en esta comprobación fue `PUERTO_INEXISTENTE`.

La ruta exige sesión: abrirla en una pestaña sin la cabecera de autenticación devuelve 401; eso no significa que el lector haya fallado. No es necesario publicar un endpoint de diagnóstico sin protección.

## JAR e inicio

Artefacto actualizado: `backend/target-panel/pesaje-3.0.0.jar`. Compilación desde backend:

```powershell
mvn -B '-Dincasa.build.directory=target-panel' package
```

Se utilizó esa salida porque una instancia Java previa mantiene abierto el JAR de `backend/target/`. No se detuvo la instancia ajena. El iniciador prefiere el artefacto `target-panel` y evita reutilizar silenciosamente un backend que sirva una versión anterior sin el panel. Para aplicar la actualización a una instancia antigua, cierre su ventana de backend de forma normal y vuelva a ejecutar el iniciador. No termine procesos desconocidos.

## Mañana con el indicador

Seleccione el COM real y los parámetros documentados en Administración → Báscula; abra el diagnóstico y compruebe las tramas. Un puerto abierto sin datos debe indicar SIN RESPUESTA DEL INDICADOR. Las tramas incompatibles deben indicar PROTOCOLO NO RECONOCIDO. Configure el parser solo cuando se hayan identificado unidad, bruto, tara y estabilidad. Solo entonces aparecerá BÁSCULA CONECTADA con peso y estabilidad reales. Al retirar el cable o vencer la lectura se bloqueará la captura automáticamente, conservando el formulario.

Siguen pendientes el cableado, controlador y protocolo real del Hiweight X10. El software no detecta automáticamente cualquier protocolo ni declara compatibilidad antes de verificarlo en el equipo.
