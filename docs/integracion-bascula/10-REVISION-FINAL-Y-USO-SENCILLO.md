# Revisión final y uso sencillo

## Lo que ve el operario

El panel Estado de la báscula muestra únicamente Desconectada, Conectando, Conectada o Necesita atención, con un mensaje y una ayuda breve. No incluye información técnica, ni siquiera plegada. Los puertos, identificación del adaptador, parámetros y diagnóstico quedan exclusivamente en Administración → Báscula.

Se eliminó la repetición del diagnóstico en Opciones de pesaje. La simulación queda plegada en Pruebas y capacitación y sigue identificada como una práctica sin báscula física.

## Cómo pesar

1. Encienda y conecte el indicador.
2. Espere BÁSCULA CONECTADA y Lista para capturar.
3. Pulse Capturar peso. INCASA confirma el peso con el servidor.
4. Complete los datos y guarde sin mover ni retirar la carga.
5. Si el peso cambia, la comunicación falla o caduca la captura, vuelva a capturar.

La lectura en vivo sigue caducando rápidamente cuando deja de llegar señal. Un peso ya capturado y confirmado dispone de hasta dos minutos para completar el registro; solo puede guardarlo la misma cuenta y una sola vez. No se aceptan pesos físicos inventados por el navegador.

## Qué se revisó

Se revisó el ciclo de apertura del puerto, fragmentación de bytes, interpretación del peso, estabilidad, captura, almacenamiento, reutilización, cambio de carga, desconexión, reconexión y funcionamiento sin equipo. Las pruebas con puerto controlado verifican el software; no se presentan como una prueba del Hiweight X10 real.

Las regresiones existentes cubren acceso, usuarios y permisos, catálogos, producción, entrada/salida, cantidades, merma, cierre, historial y documentos. Se generan certificado, ticket y reporte en pruebas, conservando el origen real de los datos.

## Punto que falta confirmar antes de la conexión física

El usuario confirmó Hiweight X10, plataforma, 4600 kg, trabajo en kg y conexión USB-RS232. No se ha identificado documentación que confirme su protocolo exacto. Se consultó como referencia el [índice de manuales HiWEIGH](https://www.hiweigh.com/manuals/), sin asumir equivalencia de marca ni trasladar el protocolo de otro modelo. El perfil inicial y los parsers ASCII están preparados para probar el equipo, pero sus parámetros no se presentan como oficiales.

Por ello no es correcto prometer que basta enchufar cualquier indicador para obtener una captura válida. Si el formato del equipo no coincide, INCASA lo indicará y mantendrá la captura bloqueada. No sustituirá el peso por una simulación.

## Arranque y artefacto

Utilice `Iniciar-INCASA2.bat`. El JAR completo actualizado se entrega en `backend/target-incasa2/pesaje-3.0.0.jar`; incluye el panel y los módulos seriales en el mismo artefacto. Si hay un backend INCASA anterior en el puerto 8080, el iniciador ofrece reiniciarlo antes de abrir la página actual. Los registros guardados se conservan en SQL Server; cierre cualquier formulario sin guardar antes de confirmar.
