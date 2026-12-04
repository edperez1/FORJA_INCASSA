# KARDEX en el sistema INCASA · implementación

Este documento describe lo que se programó para sustituir `KARDEX Noviembre 3.xlsx`.
La referencia funcional es [`analisis-kardex-incasa.md`](analisis-kardex-incasa.md).

## 1. Qué hace ahora el sistema

| Operación del Excel | Dónde está en el sistema |
|---|---|
| Hoja **Movimientos**: registrar I, E, S, D, T, desperdicios | **Movimientos → Registrar movimiento** (tipos I, E, S, D, T, DES, TR). El formulario sugiere la bodega correcta, filtra orígenes y destinos válidos y dibuja la ruta origen → destino |
| Certificado que acompaña a la bobina (`Movimientos!P`) | El número se **registra** con su entrada (E, I o D) o desde **Registrar certificado**. Una salida (S) o un traslado (TR) lo reutiliza **sin pesaje nuevo** y toma su peso |
| Control `Repite` / `Dif.` / `Num` | **Reportes KARDEX → Control de certificados** y trazabilidad de cada bobina (su recorrido completo) |
| Hojas **ALA, TRE, GAL, ROL-REC, CLA-GRA, PUA-MAL, VAR-MES, DES, SEG** | **Inventario → Kardex por bodega** (saldo inicial, producción por turno, devoluciones por planta, salidas por destino, saldo final), filtrable por bodega y familia |
| Saldo final por producto | **Inventario → Existencias** a cualquier fecha de corte, con bobinas abiertas y kg sin certificado |
| Detalle de un producto | **Inventario → Kardex de producto** con saldo corrido |
| **DIF SEM** y **DIF PT** | **Reportes KARDEX → Diferencias por planta**, con aviso cuando la planta todavía no informó su producción |
| **Prod. Mes** | **Reportes KARDEX → Producción** por planta, turno y máquina |
| **CONS / CONSTT** | **Reportes KARDEX → Consumo por aplicar** (consumo − aplicado en contabilidad) y registro de lo aplicado |
| **CP ZN** | **Reportes KARDEX → Capa de zinc** (teórico configurable) |
| **Bal. Mat.** (dañada en el Excel) | **Reportes KARDEX → Balance** por bodega |
| **N Lev Fis** | **Control de inventario → Inventario físico**: captura, cierre contra el KARDEX a la misma fecha de corte y ajuste opcional (movimientos AJ) |
| Cambio de mes y filas `I` tecleadas | **Control de inventario → Periodos**: el cierre guarda el inventario final y bloquea el mes. El saldo inicial se calcula por acumulación |
| Cargar el Excel | **Control de inventario → Importar KARDEX**: CSV de la hoja Movimientos, con vista previa y errores por fila; el mismo archivo no se carga dos veces |
| **Cat. Prod**, **Catalog CC**, máquinas | **Administración → Productos KARDEX / Centros de costo / Máquinas** (ya sembrados con los datos del Excel) |
| Bobina que entra a una producción | **Producciones → ver → Consumir bobina por certificado**: cuenta como entrada de la producción sin volver a pesar |

### Certificados de pesaje automáticos

La generación automática del certificado de pesaje (PDF al guardar cada pesaje) **se conserva en el código pero queda desactivada**:

- `incasa.certificados.generacion-automatica` (variable `INCASA_CERTIFICADO_AUTOMATICO`) vale `false` por defecto.
- Con `false`, *Pesaje en vivo* ya no abre el certificado al guardar ni muestra su botón. El historial sigue permitiendo consultarlo.
- Con `true` se recupera el comportamiento anterior sin tocar código.

## 2. Backend

Paquete nuevo `ni.com.incasa.pesaje.kardex`:

| Clase | Papel |
|---|---|
| `Movimiento`, `TipoMovimiento` | Libro mayor (nunca se borra: se anula) |
| `Certificado`, `EstadoCertificado` | Bobina y su ubicación, recalculada desde el último movimiento vigente |
| `Periodo`, `SaldoPeriodo` | Cierre mensual e inventario final |
| `ConteoFisico`, `ConteoFisicoDetalle` | Inventario físico |
| `ConsumoContable` | Consumo ya aplicado en contabilidad |
| `Importacion` | Archivos importados (huella SHA-256) |
| `CalculoKardex` | **Todos los cálculos, sin base de datos** (existencias, kardex de bodega, diferencias, consumo, producción, zinc, control de certificados) |
| `LectorKardexCsv`, `ResolutorKardex` | Lectura de la hoja Movimientos y equivalencias del Excel (alias SEM, origen de las devoluciones, E→DES) |
| `MovimientoServicio`, `CertificadoServicio`, `ReporteKardexServicio`, `PeriodoServicio`, `InventarioFisicoServicio`, `ImportacionServicio`, `CatalogoKardexServicio` | Reglas y casos de uso |
| `KardexController`, `KardexReporteController` | API `/api/kardex/**` (contrato en `front/js/api.js`, bloque 8) |

Se ampliaron, sin duplicarlas, `Area` (centro de costo: abreviatura, código contable, clase y planta física), `Producto` (Id KARDEX, código contable, familia, tipo, calibre, SAE, unidad y kg por unidad), `UnidadMedida` (factor a kg), `Totales` (las bobinas consumidas por certificado cuentan como entrada), `PesajeServicio` (no anula un pesaje que respalda un movimiento) y `Permiso` (`REGISTRAR_MOVIMIENTOS`, `GESTIONAR_INVENTARIO`).

### Reglas que aplica el servidor

- **Origen y destino según el tipo:**
  - I entra a una bodega.
  - E va de una planta o de ALA/IMP a una bodega.
  - S sale de una bodega.
  - D va de una planta a una bodega.
  - T va de una planta a PT.
  - DES va de una planta a DES.
  - TR va entre dos centros cualesquiera.
- **Un certificado nace una sola vez.** Una salida exige que la bobina esté en esa bodega, y una devolución que esté en esa planta. El producto debe coincidir con el del certificado.
- **Si el peso difiere del certificado (re-pesaje), hay que justificarlo.** Una salida sin certificado no puede dejar la bodega en negativo y también exige justificación.
- **Sólo se anula el último movimiento de una bobina.** Tampoco se anula una entrada si la bodega quedaría en negativo.
- **Un periodo cerrado no admite registrar ni anular movimientos** con fecha dentro de él.
- **Corregir un movimiento sólo cambia** el documento, las observaciones, el turno y la máquina. Producto, centros y peso no se editan: se anula y se registra de nuevo.

## 3. Migraciones (Flyway)

| Versión | Contenido | Datos existentes |
|---|---|---|
| `V5__kardex_catalogos.sql` | Columnas nuevas en `area`, `producto`, `unidad_medida`. Tablas `tipo_producto`, `producto_alias`, `maquina` | Sólo añade columnas `NULL`. `producto.nombre` pasa de 80 a 160 caracteres |
| `V6__kardex_catalogo_inicial.sql` | 40 centros, 7 tipos, 618 productos, 339 alias SEM y 13 máquinas, tomados del Excel | Un área con el mismo nombre se **completa** en lugar de duplicarse. Un producto con la misma descripción se registra con «· código». Las unidades sólo se crean si no existen |
| `V7__kardex_movimientos.sql` | `certificado`, `movimiento`, `periodo`, `saldo_periodo`, `conteo_fisico(_detalle)`, `consumo_contable`, `importacion`, permisos nuevos | Sólo inserta |

## 4. Frontend

- **Vistas nuevas:**
  - `vista-movimientos.js`
  - `vista-inventario.js`
  - `vista-kardex.js`
  - `vista-control.js`
- **Piezas compartidas:**
  - `kardex-comun.js`: catálogo en memoria, pestañas, tablas, buscador de producto y formato.
  - `kardex-modales.js`: registro de movimientos, trazabilidad y registro de certificados.
  - `kardex-catalogo.js`: pestañas de Administración.
  - `css/kardex.css`
- **Cambios en lo existente:**
  - `app.html`: menú y secciones.
  - `app.js`: enrutado y configuración.
  - `api.js`: bloque 8.
  - `vista-admin.js`: tres pestañas.
  - `vista-pesaje.js`: certificado automático condicionado.
  - `produccion-modales.js`: consumir bobina por certificado.

## 5. Pruebas

| Prueba | Qué comprueba | Resultado |
|---|---|---|
| `kardex/KardexExcelVerificacionTest` (10 casos) | Con los **5 321 movimientos reales** de noviembre (`docs/kardex-datos/movimientos-noviembre-2026.csv`) reproduce las celdas del Excel: TRE!D62…AJ62, TRE!121, TRE!129, ALA!31, GAL!52, DIF SEM, DIF PT, Repite/Dif/Num. Corrige además el filtro por turno, los rangos truncados y las diferencias por desfase | **10/10 correctas** (ejecutadas en esta sesión) |
| `kardex/LectorKardexCsvTest` (5 casos) | CSV con coma, punto y coma, decimales, fechas de serie de Excel y errores por fila | **5/5 correctas** |
| `ContratoApiTest` (+6 casos KARDEX) | De punta a punta con H2 y Flyway: catálogo sembrado, recorrido de una bobina sin re-pesar, salida sin certificado, periodo cerrado, importación única y bobina consumida por una producción | **Escritas, no ejecutadas aquí** (sin Maven ni H2 en esta sesión): ejecutar `mvn test` |
| Arranque de Spring | Mapeos JPA y las consultas `@Query` validadas al iniciar el contexto | El contexto arrancó; sólo falló la conexión a SQL Server, como se esperaba |
| Interfaz | Las 4 vistas nuevas, los modales y las 3 pestañas de Administración, con datos de noviembre | Renderizado sin errores de JavaScript |

## 6. Pendiente de confirmar con INCASA

Las reglas que el Excel no permite deducir quedaron **parametrizadas o documentadas**, sin inventarlas:

1. **Destino 17:** no existe en el catálogo, así que no se creó. Si es real, se agrega en *Centros de costo*.
2. **13 kg de Zn/t:** es el teórico del Excel; se cambia con `INCASA_ZINC_TEORICO`.
3. **Qué devoluciones se re-pesan:** el formulario admite las dos cosas, el peso del certificado o uno nuevo justificado.
4. **Las 15 entradas de GAL sin certificado:** se admiten, y el *Control de certificados* las lista.
5. **Turnos:** se admiten A, B y C. No son obligatorios porque ALA e IMP nunca los registraron.
6. **Agrupación de familias:** ALR → REC y ALG → ROL, según DIF PT. Se edita en el campo «Se procesa en» de cada centro.

## Actualización · pesaje ligado al KARDEX, turnos A/B y etapa del producto

- **Pesaje → KARDEX en una sola operación.** El formulario de pesaje tiene un bloque «KARDEX» (`front/js/pesaje-kardex.js`).
  - *Salida · producto* registra `E` producción (planta → SEM) con turno, máquina y certificado de la bobina; también `DES` desperdicio (→ DES) o `T` producto terminado (→ PT).
  - *Entrada · bobina* registra `S` de SEM a la planta por el certificado (el código de bobina).
  - El servidor guarda pesaje y movimiento en la misma transacción (`PesajeServicio.crear` → `MovimientoServicio.desdePesaje`): si el movimiento no es válido no se guarda ninguno.
  - La `S` no se liga a la producción para no contar dos veces la bobina (su pesaje ya es la entrada).
- **Turnos A y B.** El turno sólo admite A o B (el Excel sólo suma esos dos en TRE!E/F y GAL!E/F). Una entrada `E` desde una planta exige turno; los movimientos importados sin turno siguen apareciendo aparte como «sin turno». El turno elegido se recuerda en cada terminal.
- **Etapa del producto.** Columna «Etapa» en Movimientos y Existencias, tomada del tipo `TT` del código contable `CC-TT-NNNN` (01 materia prima, 02 semielaborado/en proceso, 03 duro, 04 regalvanizado, 05 terminado, 06 desperdicio).
- **Producción.** El selector de producto muestra Id KARDEX y código contable, ordenado, para encontrar cualquiera de los 618 productos tecleando su Id.
- **Migración V5** corregida para SQL Server: las restricciones que nombran columnas nuevas van en la misma sentencia `ADD`.

## Actualización · carga de todo lo registrado en el Excel

**Control de inventario → Importar KARDEX → «Cargar los datos del Excel»** (`POST /api/kardex/carga-excel`, permiso GESTIONAR_INVENTARIO) carga lo que se tecleó en «KARDEX Noviembre 3.xlsx». Lo demás son fórmulas que el sistema ya calcula.

| Hoja del Excel | Qué se carga | Dónde queda |
|---|---|---|
| Movimientos (A2:T5322) | 5 321 filas; las 5 con peso 0 se omiten | Libro de movimientos, certificados, existencias |
| N Lev Fis (columnas «Físico» C, J, Q, X) | 46 productos contados | Inventario físico de SEM al 21-11-2026 en **borrador**; no ajusta saldos hasta cerrarlo |
| CONS (columna «SISTEMA», H y S) | 17 consumos aplicados por planta y producto | Consumo contable de noviembre 2026 |

- Los datos van dentro del sistema, en `backend/src/main/resources/kardex/excel/`.
- Cada paso se omite si ya estaba cargado, así que pulsar el botón dos veces no duplica nada.
- **Incertidumbre documentada:** CONS cubre del 16 al 21 de noviembre, pero el consumo contable del sistema es mensual. Lo aplicado antes del 16 no está en el Excel, por eso el «por aplicar» del mes sale mayor que en la hoja.
