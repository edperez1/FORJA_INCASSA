# Cambios realizados

## Recuperación

Antes de editar se revisó Git. Solo estaban sin seguimiento `Iniciar-INCASA.bat` y `error-inicio.txt`. Se guardó el código de HEAD en `work/incasa-recuperacion/antes-bascula.zip` y se copiaron ambos archivos originales en esa carpeta. `error-inicio.txt` no se modificó. Los respaldos y logs se excluyen mediante `.gitignore`.

## Archivos nuevos

| Archivo | Función |
|---|---|
| backend/.../bascula/ConfiguracionSerie.java | Parámetros, validación y formato provisional |
| backend/.../bascula/ParserSerie.java | Contrato intercambiable y parser ASCII |
| backend/.../bascula/PuertoSerie.java | Adaptador jSerialComm y clasificación prudente de errores |
| backend/.../bascula/ServicioSerie.java | Hilo serial, fragmentación, estados, reconexión, diagnóstico, UUID y consumo atómico |
| backend/.../bascula/SerieController.java | Configuración y acciones protegidas por permisos y auditadas |
| backend/.../config/FrontendController.java | HTML de entrada sin caché de versiones anteriores; recursos con hash conservados |
| backend/src/main/resources/db/migration/V4__conexion_y_trazabilidad_bascula.sql | Tabla de conexión e instantáneas opcionales en pesaje |
| backend/src/test/.../bascula/ServicioSerieTest.java | Pruebas con puerto reemplazable y reloj controlado |
| backend/src/test/.../bascula/ArranqueSinBasculaTest.java | Servidor HTTP real ante fallos de dispositivo |
| front/js/estado-bascula.js | Textos y recomendaciones comunes |
| front/js/serie-admin.js | Formulario y diagnóstico dentro de Administración |
| front/js/origen-peso.js | Declaración coherente de origen en documentos |
| front/tests/bascula.test.js | Pruebas de estados, captura y conservación de formulario |
| Iniciar-INCASA.ps1 | Inicio con comprobación de API, puerto, Java, JAR y secreto oculto |
| Iniciar-INCASA2.bat | Acceso nuevo al paquete INCASA2; no usa el JAR anterior como reserva |
| docs/integracion-bascula/01–08 | Arquitectura, instalación, protocolo, pruebas y guías |

En esta tabla, `backend/...` corresponde a `backend/src/main/java/ni/com/incasa/pesaje/` y `backend/src/test/...` a su ruta equivalente de pruebas.

## Archivos modificados

- `backend/pom.xml`: jSerialComm 2.11.4.
- `bascula/BasculaWebSocketHandler.java`: origen explícito en simulación, envío de estados sin diagnóstico técnico y bloqueo de comandos físicos.
- `bascula/LecturaBascula.java`: origen y lecturaId.
- `pesaje/PesajePeticiones.java`: lecturaId en altas.
- `pesaje/PesajeServicio.java`: validación física en servidor, pesos tomados de la muestra, auditoría y validación de números finitos.
- `pesaje/Pesaje.java` y `PesajeDto.java`: UUID, momento físico e instantánea de modelo/capacidad/división; compatibilidad con filas antiguas.
- `backend/src/main/resources/application.yml`: simulación backend deshabilitada por defecto.
- `backend/src/test/java/ni/com/incasa/pesaje/ContratoApiTest.java`: contingencia para pruebas de negocio, captura física verificada, permisos y configuración persistida.
- `front/js/api.js`: rutas seriales centralizadas.
- `front/js/vista-pesaje.js`: estados físicos y avisos persistentes en la zona existente; captura identificada, bloqueo por fallo/movimiento, vigilancia de señal y conservación de campos.
- `front/app.html`: panel permanente Estado de la báscula, incluido como HTML del JAR y visible dentro de Pesaje en Vivo.
- `front/css/panel.css`: contraste y legibilidad del nuevo panel, con selectores limitados a sus elementos.
- `front/js/vista-admin.js`: montaje del panel serial en la pestaña existente.
- `front/js/certificado-modal.js`, `reportes-pdf.js` y `reportes-columnas.js`: origen real en vista previa, certificado, ticket, CSV y reporte.
- `front/package.json`: comando `npm test`.
- `Iniciar-INCASA.bat`: acceso original conservado.
- `Iniciar-INCASA2.bat`: entrada para la compilación actual en `backend/target-incasa2`.
- `Iniciar-INCASA.ps1`: comprueba API y paquete; en INCASA2 identifica el JAR de la instancia activa y pide confirmación antes de reiniciar solo una instancia antigua del proyecto.
- `.gitignore`: respaldos locales y logs.

No se sustituyeron los módulos de negocio. En `front/css/panel.css` se añadieron únicamente tres reglas limitadas al nuevo panel para conservar el contraste del cabezal y hacer legible el estado físico. Se mantienen paleta, tipografía y estilos generales. La configuración SQL Server y las migraciones V1–V3 se conservan. No se ejecutó el backend contra la base de producción durante las pruebas automatizadas.

## Indicador exacto

En `front/app.html`, dentro del cabezal de Pesaje en Vivo y antes de «Fuente de lectura», aparece el panel permanente «Estado de la báscula» (`id=estado-bascula`). Muestra estado físico, COM, última lectura física válida, captura habilitada/deshabilitada, peso/estabilidad y diagnóstico. Sin equipo y con COM ausente el título es «BÁSCULA DESCONECTADA» y el diagnóstico «PUERTO COM NO ENCONTRADO». La consulta inicial autenticada y el sondeo cada dos segundos complementan al WebSocket; un vigilante local comprueba la vigencia cada 500 ms. El panel continúa visible al seleccionar manual o simulación y jamás usa una muestra artificial como física. Los administradores con permiso de catálogos disponen de «Reintentar conexión». Los botones físicos de CERO/TARA/BRUTO permanecen deshabilitados; siguen disponibles en simulación local.
