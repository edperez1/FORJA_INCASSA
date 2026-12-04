# Arquitectura de integración de báscula INCASA

## Flujo

Indicador → adaptador USB/RS-232 o RS-485 → jSerialComm → `PuertoSerie.Real` → `ServicioSerie` → `ParserSerie` → lectura identificada → WebSocket → Pesaje en Vivo → POST de pesaje → validación y almacenamiento.

`ServicioSerie` mantiene un único hilo de dispositivo. Se inicia después de que Spring Boot está listo. Un COM inexistente, ocupado, sin respuesta o desconectado no impide servir la aplicación. Las excepciones seriales se registran y producen un estado visible; se liberan los recursos y se reintenta con una espera controlada. Una configuración serial inválida deshabilita el lector hasta corregirla en Administración, sin detener INCASA. SQL Server y Flyway siguen siendo requisitos del sistema: sus errores no se ocultan como fallos de báscula.

`PuertoSerie` aísla la biblioteca nativa y permite sustituir el hardware en pruebas. Solo lee: no transmite CERO, TARA, BRUTO ni NETO. `ParserSerie` es la interfaz para futuros protocolos. La implementación inicial utiliza un formato ASCII completo y explícito, con bruto, tara, unidad y estado. Un número aislado no constituye una lectura.

## Confianza de la captura

Cada lectura física válida recibe UUID, código de báscula, origen `conectada` y fecha del servidor. Se retienen como máximo 300 muestras dentro del tiempo de vigencia configurado. El POST envía `lecturaId`; el servidor toma de esa muestra el bruto, la tara y la estabilidad. Los valores enviados por el navegador no sustituyen los físicos.

El botón Capturar llama a `POST /api/bascula/serie/capturar`, con el identificador de una muestra reciente. El backend reserva atómicamente esa lectura para el usuario durante 120 segundos. Guardar exige la reserva del mismo usuario, una sola vez, además de comunicación física vigente y estable. Así se permite completar el formulario sin alargar artificialmente la vigencia de las lecturas en vivo. El movimiento, cambio de bruto/tara, error de protocolo, desconexión o cambio de configuración invalidan las reservas. Se limitan a 100 y una por usuario; una captura nueva reemplaza la anterior del mismo usuario. Si falla una validación de negocio después de consumirla, se exige capturar nuevamente.

La implantación prevista es una sola instancia Java por indicador. No se debe distribuir el lector entre múltiples instancias ni abrir el mismo COM desde otra aplicación. Los UUID no se recuperan del historial tras un reinicio; ninguna lectura anterior vuelve a ser utilizable.

## Modos y documentos

- Físico: solo una lectura validada del servidor.
- Simulación: decisión explícita del operario; el backend la rechaza por defecto para almacenamiento. El simulador del backend siempre emite `origen=simulador` y no abre hardware.
- Manual: contingencia explícita bajo el permiso existente PESAR, con registro de origen y auditoría.

La migración V4 añade configuración serial y campos opcionales de trazabilidad e instantánea del equipo. No modifica pesos anteriores ni elimina registros. Los históricos sin UUID no se presentan como verificados por esta integración. Certificado, ticket, CSV y reporte muestran el origen. Los nuevos registros conservan modelo, capacidad y división al capturar; los históricos conservan la relación anterior con el catálogo.

## Límites

Diagnóstico: últimas 20 tramas y últimos 20 errores en memoria. Una trama se limita a 512 caracteres; los bytes no ASCII se muestran como hexadecimal limitado. Los diagnósticos completos requieren GESTIONAR_CATALOGOS; el WebSocket solo emite estado y lecturas. Se conservaron paleta y tipografías; las tres reglas CSS nuevas se limitan al contraste y tamaño de texto del panel físico.
