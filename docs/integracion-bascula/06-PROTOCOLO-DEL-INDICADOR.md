# Protocolo provisional ASCII

**Este formato es un ejemplo de integración; no es el protocolo oficial del Hiweight X10.**

Ejemplos sintéticos, terminados en CRLF:

```text
ST,+1200.0,10.0,kg\r\n
US,+1198.5,10.0,kg\r\n
ST,+0.0,0.0,kg\r\n
```

ST significa estable y US inestable únicamente en este ejemplo. Los campos son estado, bruto, tara y unidad. El servidor calcula neto como bruto menos tara. Cero se puede visualizar, pero no guardar como pesaje con bruto mayor que cero.

Formato inicial, tal como se introduce en Administración (una sola barra invertida):

```regex
(?<estado>ST|US),(?<bruto>[+-]?[0-9]+(?:\.[0-9]+)?),(?<tara>[+]?[0-9]+(?:\.[0-9]+)?),(?<unidad>kg)
```

Se exige coincidencia de la trama completa. No se utiliza búsqueda parcial de números. La configuración requiere los grupos `estado`, `bruto`, `tara` y `unidad`. El código de estabilidad y el terminador CR, LF o CRLF son configurables. Las expresiones las mantiene un administrador técnico autorizado; evite expresiones ambiguas o con retroceso costoso.

La unidad operativa aceptada es kg, según el diseño existente. No hay conversión implícita desde libras, gramos ni toneladas. Si el equipo transmite otra unidad, un parser nuevo debe convertirla de forma explícita y probada. El bruto y la tara deben respetar la división de la báscula y caber en su capacidad; valores negativos o incompatibles solo producen diagnóstico. Se mantiene el almacenamiento de pesos a décimas del sistema existente: se rechazan lecturas que requieran más decimales, en vez de redondearlas silenciosamente.

La tara física debe venir identificada en el protocolo. No se sustituye por un valor escrito por el navegador. Si solo se dispone del peso mostrado, hay que conocer también si es neto o bruto y cómo obtener la tara antes de implementar un protocolo físico confiable.

## Fragmentos y errores

Los bytes se acumulan hasta el terminador completo. La fragmentación entre lecturas y la recepción de varias tramas juntas están contempladas. Una trama mayor de 512 caracteres o con bytes no ASCII se descarta hasta el siguiente terminador. No se recupera un supuesto peso válido de la cola de una trama corrupta.

Los últimos 20 ejemplos se muestran solo en Administración. HEX indica bytes incompatibles con ASCII; PARCIAL indica que llegó información sin el terminador esperado antes del vencimiento. El origen físico permanece bloqueado hasta obtener una trama completa válida y estable.

## Añadir el protocolo real

1. Conserve muestras reales con y sin carga, tara y estabilidad.
2. Documente campos, cabeceras, checksum, signo, unidades y modo bruto/neto conforme al fabricante.
3. Si basta el ASCII configurable, cambie el formato y pruebe los casos válidos e inválidos. Si se requiere checksum, binario, consulta/respuesta u otro estado, añada una implementación de `ParserSerie` y su selección explícita en `ConfiguracionSerie`/`ServicioSerie`.
4. Mantenga las mismas validaciones posteriores y la emisión exclusiva desde el lector backend.
5. Añada pruebas de bytes fragmentados, errores y límites; repita la prueba presencial.

Los comandos físicos requieren una ampliación separada respaldada por el manual del fabricante. La implementación actual no envía bytes al indicador.
