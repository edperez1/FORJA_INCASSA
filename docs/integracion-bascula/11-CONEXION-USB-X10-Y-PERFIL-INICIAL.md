# Conexión de Hiweight X10 por USB-RS232

## Equipo confirmado

Hiweight X10, báscula de plataforma, capacidad máxima 4600 kg y trabajo en kg. Las bobinas cercanas a 2000 kg y los productos de 50 a 3000 kg son referencias de operación, no restricciones. Se aceptan pesos positivos inferiores a 50 kg y superiores a 3000 kg si respetan capacidad, estabilidad y división configurada.

La memoria interna del indicador no se consulta: no se han confirmado comandos para hacerlo. La integración actual prioriza lectura en tiempo real y no transmite órdenes de calibración, cero, tara ni consulta de memoria.

## Perfil inicial provisional — NO CONFIRMADO por el fabricante

| Parámetro | Valor preparado |
|---|---|
| Puerto | AUTO: un único adaptador reconocido como USB |
| Identificación del adaptador | Se recuerda tras recibir un formato compatible; también al guardar un puerto identificado desde Administración |
| Velocidad | 9600, provisional |
| Datos / paridad / parada | 8 bits, ninguna, un bit; provisionales |
| Control de flujo | Ninguno, provisional |
| Terminador | AUTO: CR, LF o CRLF, detección pasiva |
| Parser | AUTO: formatos completos admitidos o ASCII configurable |
| Silencio | 3000 ms |
| Reintento | 5000 ms |
| Capacidad / unidad | 4600 kg / kg |
| División | Valor configurado en Administración; el 0.5 kg previo no se declara como especificación oficial confirmada |

La configuración ya guardada tiene prioridad. No se sobrescribe una elección previa del administrador. Cambiar puerto, velocidad, terminador o parser no requiere recompilar.

## Detección de adaptadores

Cada dos segundos se actualiza la lista que proporciona Windows mediante jSerialComm. Administración muestra COM, descripción e identificación cuando están disponibles. AUTO solo elige un único candidato USB; no abre al azar varios dispositivos. Si hay varios, un administrador debe seleccionar el de la báscula.

Para reconocer un adaptador conocido con otro número COM se utiliza fabricante/producto USB y número de serie. Si no hay número de serie, puede utilizarse la ubicación física USB. Una identidad ambigua no se considera suficiente: no se elige el primer dispositivo. Sin identificadores disponibles habrá que seleccionar el puerto; con identidad basada en ubicación puede ser necesario volver a seleccionar al cambiar de conector físico.

Detectar el adaptador solo significa que está disponible en Windows. Un puerto abierto tampoco confirma conexión con el indicador. Solo las lecturas válidas y recientes permiten declarar comunicación física operativa.

## Formatos ASCII de prueba

Estos ejemplos son sintéticos y NO se atribuyen al X10:

```text
ST,+2000.0,0.0,kg
US +1999.5 0.0 kg
ST,GROSS=+2000.0,TARE=10.0,UNIT=kg
```

Incluyen estabilidad, bruto, tara y unidad. AUTO registra el nombre del parser que coincide. El formato configurable utiliza grupos `estado`, `bruto`, `tara` y `unidad`. Los números sueltos y formatos que no permitan identificar estos datos no se convierten en pesajes. Las tramas desconocidas se conservan para diagnóstico; no se inventa tara, estabilidad ni unidad.

## Mañana: trabajador

1. Conecte el USB-RS232 y encienda el indicador.
2. Abra INCASA con el iniciador actualizado.
3. Espere Conectada y compruebe el peso visible.
4. Con carga estable, pulse Capturar peso, complete el registro y guarde sin moverla.
5. Si aparece Necesita atención, siga la ayuda breve y solicite al administrador revisar la conexión.

## Mañana: administrador

1. Abra Administración → Báscula y compruebe el adaptador detectado.
2. Si AUTO encuentra varios, seleccione el correcto y guarde.
3. Si hay datos desconocidos, abra el diagnóstico y compare con el manual del indicador. Ajuste velocidad, paridad, terminador o parser según la configuración real.
4. Confirme también la división de escala configurada. No cambie calibración ni suponga parámetros oficiales.
5. Habilite en el propio indicador la salida compatible siguiendo sus instrucciones. INCASA no envía órdenes para activar esa salida.

Si las tramas coinciden con un formato admitido y los parámetros son correctos, la lectura y captura no requieren programar. La compatibilidad definitiva requiere probar el equipo real; no se garantiza que un protocolo desconocido se interprete automáticamente.

## Resultado del software y evidencia

51 pruebas de backend y 19 de frontend aprobadas. Compilación Maven y Vite correctas. Se comprobó la interfaz servida por el JAR, su coincidencia con HTML/JavaScript empaquetados y la marca de versión del iniciador. La instancia existente en localhost:8080 respondió HTTP 200; para no interrumpirla, el nuevo JAR se comprobó en localhost:18080 con H2 temporal y jSerialComm real, sin cambiar SQL Server de planta.

No se detectaron adaptadores durante la comprobación sin equipo. El panel mostró Desconectada, el mensaje y ayuda solicitados, sin puerto ni datos técnicos, y el botón Capturar peso permaneció deshabilitado. Se verificaron Administración y el guardado de parámetros.

La instancia que ya estaba abierta utiliza el JAR anterior de `backend/target/`. Su API de estado de instalación respondió 200, pero la petición de su página para comprobar versión agotó el tiempo de espera. El iniciador informa cómo reiniciarla y no la termina automáticamente. El JAR nuevo se comprobó por separado y debe cargarse reiniciando esa instancia con el iniciador actualizado.

Evidencias: `evidencia-panel-operario-x10.jpg` y `evidencia-x10-usb-final.json`. La instancia y cuenta de prueba son temporales. Los ensayos de conexión positiva y cambio de COM usan dispositivos controlados de prueba, sin atribuirlos al hardware X10 real.
