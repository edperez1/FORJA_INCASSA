# Auditoría · «KARDEX Noviembre 3.xlsx» contra el sistema INCASA

Fecha: 22-11-2026. Fuente: el Excel original, sin modificar. Las comprobaciones se hicieron con scripts que leen el Excel y con pruebas automáticas del backend (`backend/src/test/.../kardex`).

## 1. Datos registrados (tecleados) en el Excel

| Dato del Excel | En el Excel | En el sistema | Resultado |
|---|---|---|---|
| Movimientos (filas 2-5322) | 5 321 filas | 5 321 en `kardex/excel/movimientos-noviembre-2026.csv` | **Idénticas.** Base, Turn, Trans, Fecha, Peso y Cert. coinciden fila por fila (0 diferencias) |
| Movimientos importables | 5 321 | 5 316 | Las 5 filas con peso 0 no son un movimiento válido y se informan como error de la fila |
| Productos de Cat. Prod (con Id KARDEX) | 571 | 571 de 571 | Ningún producto falta |
| Productos en el catálogo del sistema | — | 618 | 47 más: filas de Cat. Prod sin Id o con Id repetido, que se conservan para no perder códigos |
| Código contable (Cat. Prod!B) | 571 | 571 | Igual. `CLASC2.510` está repetido en el Excel: se resuelve como lo hace el VLOOKUP (primer código) y el segundo producto queda sin Id, documentado |
| Código sin encabezado (Cat. Prod!C, p. ej. `0402-0001`) | 195 | **195** | No estaba cargado. Se agregó la columna `codigo_alterno` (V8 y V9). También se busca por este código |
| Descripción (Cat. Prod!D) | 571 | 571 | 16 tenían espacios dobles que se habían recortado. V9 restaura el texto exacto |
| SAE (Cat. Prod!E) | 12 | 12 | Igual |
| UM (Cat. Prod!F) | 223 | 223 | Misma unidad. «ATADOS/Rollo» se guardan en el catálogo de unidades (atado, rollo) |
| Peso kg por unidad (Cat. Prod!G) | 182 | 182 | Igual |
| Número (Cat. Prod!H, columna «N.») | 305 | 305 | Igual |
| Alias «SEM…» (Cat. Prod!A) | 339 | 339 | Igual. La búsqueda no distingue mayúsculas (`SEMGALQ2mm`) |
| Centros de costo (Catalog CC) | 40 | 40 | Igual, con su abreviatura, código y clase |
| Tipos de producto (TT del código) | 6 | 6 (+ «07 Otro») | Igual |
| Transacciones | E, S, D, I, T, F | E, S, D, I, T, DES, TR, AJ | F (Inventario final) = inventario físico con ajuste (AJ) |
| Máquinas (Movimientos!I) | 13 | 13 | Igual |
| Levantamiento físico (N Lev Fis, columnas «Físico») | 46 productos | 46 | Se cargan con «Cargar los datos del Excel» |
| Consumo aplicado (CONS, columna «SISTEMA») | 17 | 17 | Igual |

## 2. Exportación: lo mismo que la hoja «Movimientos»

**Movimientos → Exportar formato KARDEX** genera un CSV con las mismas 20 columnas y el mismo encabezado que la hoja (`Base,2,Codigo,Origen,Bodega,Destino,Descripción,N.,Maq,,,Turn,Trans,Fecha,Peso (kg),Cert.,Repite,Dif.,Num,TRE`). Se puede pedir por semana, mes, año o rango. El archivo se puede volver a importar.

**Prueba de ida y vuelta** (`ExportadorKardexTest`): las filas reales de noviembre se pasan por lo que guarda el sistema y luego por la exportación. Se compararon las 5 316 filas en 17 columnas (A-F, H, I, L-T): **0 diferencias**. Las columnas calculadas también coinciden:

- Repite = COUNTIF
- Dif. y Num = control del par de certificados
- La regla «SEM» + Id en las salidas de SEM
- El desperdicio escrito como «E» con bodega DES
- El origen de los saldos iniciales tomado de la familia

## 3. Hojas calculadas: dónde está cada una en el sistema

| Hoja | Pantalla | Verificación |
|---|---|---|
| TRE, GAL, ALA (kardex por planta) | Inventario → Kardex por bodega | TRE!62, TRE!121, TRE!129, ALA!31 y GAL!52 iguales (en GAL se suman también los movimientos sin turno) |
| DIF SEM / DIF PT | Reportes KARDEX → Diferencias por planta | Iguales, con ALR→REC y ALG→ROL |
| Prod. Mes | Reportes KARDEX → Producción | Por planta, turno A/B y máquina |
| CONS | Reportes KARDEX → Consumo por aplicar | Con lo aplicado de la hoja |
| CP ZN | Reportes KARDEX → Capa de zinc | Teórico de 13 kg/t configurable |
| N Lev Fis | Control de inventario → Inventario físico | Físico contra KARDEX y ajuste |
| Columnas Repite, Dif., Num | Reportes KARDEX → Control de certificados | Igual |
| DES | Reportes y Movimientos (tipo DES) | Igual |
| Bal. Mat. | Reportes KARDEX → Balance | La hoja del Excel está dañada (#REF!); el sistema la calcula completa |
| ROL-REC, CLA-GRA, PUA-MAL, VAR-MES | Kardex por bodega filtrado por familia | Sin rangos truncados |
| SEG, SEG1, CONSTT, Informe 4 | — | Obsoletas o copias según el análisis; no se replican |

## 4. Diferencias intencionales (errores del Excel que no se copian)

- **Rangos truncados.** `SUMIFS` con rangos cortados omiten salidas. El sistema suma todas.
- **Movimientos sin turno.** En el Excel desaparecen de las hojas por planta. En el sistema aparecen como «sin turno».
- **Celdas dañadas.** 668 celdas con `#REF!`.
- **Periodos mezclados.** N Lev Fis y DIF PT usan fechas distintas.

## 5. Incertidumbres documentadas

- **CONS** cubre del 16 al 21 de noviembre, pero el consumo contable del sistema es mensual. Lo aplicado antes del 16 no está en el Excel.
- **Id KARDEX repetido.** `CLASC2.510` está dos veces en Cat. Prod. Hay que confirmar con contabilidad cuál de los dos códigos es el correcto.
