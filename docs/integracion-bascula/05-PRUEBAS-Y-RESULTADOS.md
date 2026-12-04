# Pruebas y resultados

Las pruebas utilizan H2 en modo SQL Server y adaptadores controlados. No abren el COM físico ni usan las credenciales de la base de planta.

## Resultado final — 29 de octubre de 2026

| Verificación | Resultado |
|---|---|
| Maven `mvn -B -o '-Dincasa.build.directory=target-panel' package` | BUILD SUCCESS, JAR ejecutable generado con jSerialComm y frontend |
| Compilación INCASA2 `mvn -B -o '-Dincasa.build.directory=target-incasa2' package` | BUILD SUCCESS; `backend/target-incasa2/pesaje-3.0.0.jar` nuevo |
| ServicioSerieTest | 30 pruebas, 0 fallos, 0 errores |
| ArranqueSinBasculaTest | 2 pruebas HTTP reales; API/página disponibles ante fallos COM y HTML actualizado sin caché por fecha de otro JAR |
| ContratoApiTest | 19 pruebas, 0 fallos, 0 errores |
| Total backend | 51 pruebas aprobadas |
| `npm.cmd test` | 19 pruebas aprobadas: panel sencillo sin información técnica, consulta inicial, captura confirmada, vigencia, separación de simulación y documentos |
| `npm.cmd run build` | Correcto |
| `npm.cmd run build:java` | Correcto; recursos incluidos en el JAR final |
| Analizador PowerShell del iniciador | Sin errores sintácticos |
| `Iniciar-INCASA2.bat` | Verificado en disco; selecciona exclusivamente target-incasa2; PowerShell válido |
| Comprobación INCASA2 | Detecta el backend target-panel activo y se niega a declararlo como paquete INCASA2 en modo solo comprobar; no lo cierra |
| JAR INCASA2 | Incluye `app.html` con `estado-bascula`, bundle actual y clases `ServicioSerie`, `ParserSerie`, `PuertoSerie` |
| `git diff --check` | Sin errores |

Las advertencias de metadatos de repositorios Maven opcionales y la opción npm existente `strict-peer-dependencies` no impidieron compilar. El primer intento Maven encontró la caché `.m2` fuera del permiso del sandbox; se repitió con autorización para utilizarla. No se cambió la seguridad global del sistema.

## Cobertura

`ServicioSerieTest`: puerto inexistente, ocupado, acceso denegado, fallo genérico, reconexión, bytes fragmentados, varias tramas en un bloque, números sin formato, unidades incorrectas, signo negativo, capacidad, división, tara inválida, trama demasiado larga, bytes no ASCII, diagnóstico limitado, silencio, dispositivo desconectado, estabilidad, antigüedad, báscula equivocada, doble captura, invalidación por movimiento/error, parámetros, terminador y separación de simulación backend.

Incluye además identificación USB, selección AUTO sin adivinar entre dispositivos, reconocimiento tras cambio de COM, inventario aun con lector desconectado, persistencia de identidad, parsers CSV/espacios/etiquetas, terminadores AUTO, reservas de captura por usuario y aceptación de pesos de 1 a 4600 kg conforme a la división configurada (sin imponer el rango orientativo de producción).

`ArranqueSinBasculaTest`: levanta Tomcat y hace peticiones HTTP reales por localhost ante puerto inexistente, ocupado y acceso denegado. Verifica que `/api/auth/estado` responde 200. Usa un puerto HTTP libre asignado automáticamente para no interferir con 8080.

También verifica que `/app.html` responde 200 y `Cache-Control: no-store` incluso con `If-Modified-Since` de una fecha posterior. Se evita servir un HTML anterior por las fechas fijas de los JAR reproducibles.

`ContratoApiTest`: conserva la regresión de autenticación, roles, catálogos, producciones, pesajes, cantidades, límites entrada/salida, merma, cierres, historial y documentos. Añade rechazo de origen físico sin UUID, uso de peso/tara del servidor frente a los valores falsos enviados por cliente, rechazo de reutilización, permiso serial y persistencia de configuración. La migración V4 se aplica sobre las migraciones anteriores en H2.

`front/tests/bascula.test.js`: WebSocket abierto no significa hardware; lectura física válida habilita captura y deshabilita comandos; simulación backend no se confunde con física; un fallo conserva el formulario; capturas antiguas/inestables se bloquean; manual no se sobrescribe; mensajes útiles y declaraciones de origen. Las pruebas utilizan un DOM mínimo: no sustituyen la revisión visual en el navegador de planta.

También se ejecutan los generadores jsPDF de certificado, ticket y reporte con el logotipo real leído del repositorio. Se verifica que producen documentos y muestran el origen manual, sin declarar lectura certificada de celda. Esto no sustituye la revisión de impresión y disposición visual en planta.

## Comandos

```text
backend: mvn -B test
backend: mvn -B package
front: npm.cmd test
front: npm.cmd run build
front: npm.cmd run build:java
```

El iniciador PowerShell se verifica con el analizador sintáctico y con `-SoloComprobar`, sin lanzar producción ni solicitar secretos durante las pruebas.

## Pendiente de prueba física

- Protocolo y parámetros reales del Hiweight X10, cableado y adaptador.
- Comportamiento y códigos de error del controlador COM instalado.
- Estabilidad, unidades y comparación con una carga conocida.
- Reconexión por cable real y exclusividad del COM con otro programa.
- Aplicación de V4 sobre la instalación SQL Server de planta: se probó la migración en H2; no se modificó la base real.
- Revisión visual e impresión con el navegador y la impresora térmica de planta.

No se afirma compatibilidad física ni calibración del indicador. La suite prueba el software con datos sintéticos claramente identificados como pruebas.

La comprobación adicional sin báscula sí utilizó jSerialComm real y el JAR ejecutable, con H2 temporal en localhost:18080. Véase `09-VERIFICACION-DEL-PANEL-FISICO.md`, la respuesta JSON y la captura de pantalla guardadas junto a esta guía.
