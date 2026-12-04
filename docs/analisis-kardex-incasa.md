# Análisis funcional y técnico del KARDEX de INCASA

**Fuente analizada:** `KARDEX Noviembre 3.xlsx` (22 hojas, 7 ocultas), periodo 31-oct-2026 → 21-nov-2026.
**Sistema comparado:** repositorio `FORJA_INCASSA` (backend Spring Boot + SQL Server, frontend Vite).
**Estado:** análisis para aprobación. No se modificó código ni el Excel original.

> Nota de método. El paquete complementario de CSV mencionado en la solicitud no llegó a esta sesión; se generaron extractos propios a partir del Excel (sólo filas con datos: `Movimientos` hasta la fila 9 337, catálogos hasta su último registro real). Todas las cifras de este informe salen de esos extractos y de los valores en caché del libro. Convención de etiquetas: **[V]** fórmula o regla válida, **[E]** error o referencia dañada, **[H]** hipótesis que debe confirmar INCASA.

---

## 0. Resumen ejecutivo

1. **El KARDEX no es un registro de pesajes: es un libro mayor de movimientos de bobinas entre plantas y una bodega central de semielaborado (SEM, centro 01).** Cada bobina se identifica por un **número de certificado** que nace cuando una planta la produce (movimiento `E` a SEM) y se **reutiliza sin volver a pesar** cuando sale hacia la siguiente planta (movimiento `S`).
2. En el periodo hay **5 321 movimientos reales** y **2 882 certificados**. 2 356 certificados aparecen exactamente dos veces (entrada + salida) y **en los 2 356 pares el peso de salida es idéntico al de entrada** (`Movimientos!R`, Dif = 0) y el producto es el mismo (`Movimientos!S`, Num = 0). Esto prueba que la salida de SEM no se pesa de nuevo.
3. **El inventario de SEM cuadra al kilo a nivel de bobina:** saldo por producto (546 667 kg) = certificados abiertos (545 089 kg) + movimientos sin certificado (1 578 kg), con 0 diferencias en los 112 productos con movimiento.
4. Los productos con prefijo **`SEM`** no son productos distintos: son un truco de fórmula. `Movimientos!B = MID(A,1,3)` toma las tres primeras letras del Id; si el Id empieza por `SEM`, el origen resuelto es `01` (bodega SEM). Comparten el código contable del producto base (`Cat. Prod!A28 = "SEM"&A5`).
5. El sistema actual resuelve muy bien **la captura certificada del peso** (báscula, folio, auditoría, anulación) y el **control de merma por orden de producción**, pero **no tiene** catálogo contable de productos, centros de costo, bodegas, libro de movimientos, existencias, turnos, máquinas, periodos ni conciliaciones. Además, **obliga a pesar de nuevo la bobina que entra a proceso**, cuando INCASA la consume por certificado.
6. El Excel tiene errores que **no deben reproducirse**: 668 celdas con `#REF!`, 9 bloques de `SUMIFS` con rangos truncados que omiten hasta 306 t de salidas, movimientos sin turno que desaparecen de los reportes por planta, y reportes que comparan periodos distintos (la "diferencia en contra" de −353 t en `DIF PT` es mayormente desfase de fechas).

---

## 1. Mapa del negocio y sus procesos

### 1.1 Flujo físico real (reconstruido con los pares de certificado)

Matriz de pares `E/I/D → S` por certificado (planta que dejó la bobina en SEM → planta que la recibió):

| Planta que produce \ recibe | TRE | RET | GAL | CLA | VAR | ROL | REC | PUA | GRA | MAL | AMA | CAR |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| ALA (alambrón, bodega MP) | 494 | | | | | | | | | | | |
| TRE (trefilado) | | 122 | 433 | 162 | 338 | 56 | 1 | | | | | |
| RET (retrefilado) | | | 186 | 10 | 1 | 113 | | | | | | |
| GAL (galvanizado) | | | | | | 25 | | 191 | 54 | 35 | 2 | 3 |
| IMP (importado) | | | | | | | | 98 | | 4 | | |
| ROL (rollo 100 lb) | | | | | | | 28 | | | | | |

```
Alambrón (ALA/IMP, centro 00)
   │  E a SEM (certificado del proveedor/recepción)
   ▼
SEM ─S→ TREFILADO (02) ─E→ SEM ─S→ RETREFILADO (03) ─E→ SEM
                                 ├─S→ GALVANIZADO (05) ─E→ SEM ─S→ PÚAS (10) / GRAPAS (07) / MALLA (11) / ROLLOS (08)
                                 ├─S→ CLAVOS (06)
                                 ├─S→ VARILLAS END. (09)
                                 ├─S→ ROLLO 100 LB (08) ─E→ SEM ─S→ RECOCIDO (04)
                                 └─S→ MES (12), consumos 15.x, venta 15.10, segunda 15.12
Plantas de producto terminado ─T→ PT (14)   (informe semanal, sin certificado)
Toda planta ─E→ DES (13)                     (desperdicio, sin certificado)
Toda planta ─D→ SEM                          (devolución, con certificado)
```

### 1.2 Ciclo de vida de una bobina

| Paso | Movimiento | ¿Pesaje nuevo? | Evidencia |
|---|---|---|---|
| Saldo al cierre del mes anterior | `I` (Trans=I, fecha 31-oct) con el **mismo** certificado | No | 468 filas `I`; patrón `IS` en 387 certificados |
| Producción de una planta | `E` origen planta → destino SEM (01), con turno y máquina | **Sí** (aquí nace el certificado) | 2 334 `E`; Maq presente en 99 % de TRE/RET |
| Despacho a la siguiente planta | `S` con Id `SEM…`, origen 01 → destino planta | **No**: mismo certificado y mismo peso | 2 356 `S`; Dif = 0 en todos los pares |
| Devolución de la planta | `D` origen planta → SEM, con certificado | Sí o reutiliza el peso (confirmar) | 139 `D`; patrón `DS` en 129 certificados |
| Bobina en existencia | certificado con entrada y sin salida | — | 526 certificados abiertos = 545 089 kg |
| Producto terminado | `T` planta → PT (14), agregado por producto y semana | No (cifra informada) | 24 filas, fechas 07-nov y 14-nov |
| Desperdicio | `E` planta → DES (13), sin certificado | Sí (pesaje de chatarra) | 44 filas, fechas 01-nov y 09-nov |

### 1.3 Cadena Pesaje → Certificado → Producto → Origen/Destino → Movimiento → Inventario → Producción → Reportes

```
Pesaje en planta productora ──► Certificado n.º (6 dígitos, 217699…297653)
        │                                  │
        ▼                                  ▼
Producto (Id KARDEX → código contable) ── Movimiento E (planta → SEM)
                                           │
                     Inventario SEM por certificado (abierto)
                                           │
Movimiento S (SEM → planta) reutiliza certificado y peso ──► consumo de la planta
                                           │
Hojas por planta (TRE, GAL, ROL-REC, CLA-GRA, PUA-MAL, VAR-MES, DES)
        │  SUMIFS por código, centro, tipo, turno y fechas
        ▼
Reportes: DIF SEM, DIF PT, Prod. Mes, CP ZN, CONS, N Lev Fis, Bal. Mat., SEG, Informe 4
```

---

## 2. Diccionario de códigos

### 2.1 Centros de costo / plantas / bodegas (`Catalog CC!A7:C46`)

| Abrev. | Código | Descripción | Papel observado en `Movimientos` |
|---|---|---|---|
| ALA | 00 | Bodega MP (alambrón) | Origen de `E` de alambrón |
| IMP | 00 | Importado | Origen de `E/D/I` de galvanizado importado (**comparte código 00 con ALA**) |
| SEM | 01 | Semielaborado | Bodega central; destino de `E/I/D`, origen de `S` |
| TRE | 02 | Trefilado | Planta (máquinas 1, 2, 5, 9, 13, 17, 20, 21) |
| RET | 03 | Retrefilado | Planta (máquinas 2, 10, 11, 17, 18) |
| REC | 04 | Recocido | Planta |
| GAL / REG | 05 | Galvanizado / Regalvanizado | **Comparten 05** |
| CLA | 06 | Clavos | Planta PT |
| GRA | 07 | Grapas | Planta PT |
| ROL / ALT / ALG / ALR | 08 | Rollo 100 lb / Alambre trefilado / galvanizado / recocido | **Cuatro abreviaturas con 08** |
| VAR | 09 | Varillas enderezadas | Planta PT |
| PUA | 10 | Púas | Planta PT |
| MAL | 11 | Malla ciclón | Planta PT |
| MES / PAN / LOC / ARM | 12 / 12.2 / 12.3 / 12.4 | Malla electrosoldada, panel, loceta, armadura | Sin movimientos en el periodo |
| DES | 13 | Desperdicio | Bodega de desperdicio |
| PT | 14 | Productos terminados | Destino de `T` |
| CAR | 15.0 | Carretes | Destino de `S` |
| AMTRE…AMMES | 15.1–15.11 | Consumos internos (para trefilado, galvanizado, púa, malla, rollos, enderezadora, recocido, clavos, SUMINSA, MES); **15.10 = Venta** | Columnas de salidas en TRE/GAL |
| SEG | 15.12 | Segunda | Salidas a segunda |
| GALD | 16 | Galvanizado duro | — |
| REP | 18 | Reposición | — |
| AMA | 19 | Amarra | Destino de `S` |
| END | 20 | Varilla cortada | Columna TRE!N/AH |
| **17** | — | **No existe en el catálogo** | Usado como destino en `ALA!I` ("Préstamo"), `GAL!AN` ("Venta") y `SEG!F/N/V` → **[H]** |

Regla derivada: **la abreviatura es la clave, no el código.** El código numérico es el centro contable y se repite.

### 2.2 Tipos de transacción (`Catalog CC!E7:H12`)

| Código | Significado | Filas | Origen → Destino |
|---|---|---|---|
| I | Saldo inicial | 468 | planta del producto → SEM (01) |
| E | Entrada | 2 334 | planta → SEM (2 290) o DES (44) |
| S | Salida | 2 356 | SEM → planta / consumo / venta |
| D | Devolución | 139 | planta → SEM |
| T | Terminado | 24 | planta PT → PT (14) |
| F | Inventario final | 0 | Previsto en `Movimientos!D`, nunca usado |

### 2.3 Tipo de producto (`Catalog CC!G18:H23`) y estructura del código contable

Código contable `CC-TT-NNNN`: `CC` = centro de costo de la familia, `TT` = tipo de producto, `NNNN` = correlativo.

| TT | Tipo | Productos (no-SEM) |
|---|---|---|
| 01 | Materia prima | 52 |
| 02 | Semielaborado | 177 |
| 03 | Duro / segunda (en galvanizado) | 31 |
| 04 | Regalvanizado / desperdicio de trefilado (**el uso del 04 no es consistente: `02-04-0001` es "Desperdicio de óxido"**) | 33 |
| 05 | Producto terminado | 233 |
| 06 | Desperdicio (y "segunda" en púas/malla: `10-06-…`, `11-06-…`) | 87 |
| 07 | (sin descripción en catálogo) | 5 |

### 2.4 Catálogo de productos (`Cat. Prod`)

- 1 153 Id: **752 base + 401 con prefijo SEM**; 921 con código contable válido; 193 filas sin código (encabezados de sección o variantes).
- Columnas: `A` Id KARDEX (prefijo de planta + calibre + variante, p. ej. `TRE14`, `GALP13E`, `ALA5.5.8`), `B` código contable, `D` descripción, `E` grado SAE, `F` UM de presentación, `G` peso por unidad (kg), `H` número correlativo (usado como `Movimientos!H "N."`).
- Prefijos: TRE 142, GAL 113, ALA 81, CLA 67, PUA 58, VAR 55, RET 45, MES 39, REG 29, MAL 23, ALG 22, ROL 11, PAN 11, ARM 10, ALT 9, REC 8, GRA 8, ALR 8, IMP 6, LOC 6, ZUN 1.
- Variantes por sufijo del Id: `P`/`S` (primera/segunda), `E`/`S` en calibres (estándar/especial, p. ej. `GALP13E`, `GALP13S`), `M` (masaca/maquila), `B` (bolsa), `R`/`CH`/`MY` (origen ruso/chino/Mayacero del alambrón).
- UM de presentación: Kg 103, Rollo 67, Unidad 53, Rollos 42, Atados 18, QQ 2, Tm 1, Mil 1 (**"Rollo"/"Rollos" y "Kg"/"kg" duplicados**).
- **Códigos contables compartidos por Id distintos**: `06-05-0011` (`CLASC116B` y `CLAC0.517`) y `06-05-0015` (`CLASC1.514` y `CLASC1.514M`). Como todas las hojas suman por código, esos productos se mezclan **[E/H]**.
- Filas residuales: debajo de la fila ~1 110 hay movimientos antiguos (2014) pegados en el catálogo (`Cat. Prod!L1115:Q2314`), que hacen que Id como `ALA5.5.8` aparezcan 49 veces. `VLOOKUP` toma la primera coincidencia, así que hoy no altera resultados, pero es basura que no debe migrarse. Lo mismo en `Catalog CC!A497:Q1116` (movimientos de 2018).

### 2.5 Unidades y conversiones

| Conversión | Dónde | Estado |
|---|---|---|
| 1 qq (quintal, 100 lb) = 45.36 kg | `GAL!H8 = G8/45.36`, `ROL-REC!P18`, `CLA-GRA!M8 = 45.36`, `SEG!H64` | [V] |
| lb → kg = ÷ 2.2046 | `Cat. Prod!G808 = 49.5/2.2046` y 49 celdas similares | [V] |
| kg por unidad de presentación | `Cat. Prod!G` (clavos 45.36 kg/caja; `ALTRE5.8` QQ = **22.046** kg) | **[H]** 22.046 no es un quintal; confirmar |
| Unidades físicas | `SEG!M` suma `Movimientos!J`, columna **vacía** (sin encabezado) | [E] las unidades no se capturan |

---

## 3. Explicación funcional de las 22 hojas

| # | Hoja | Visible | Función | Fórmula clave | Observaciones |
|---|---|---|---|---|---|
| 1 | `N Lev Fis` | sí | Levantamiento físico vs KARDEX por familia (MP, trefilado, retrefilado, galvanizado) | `D6 = ALA!J9` (saldo **final**); `K6 = TRE!D8` y `Y6 = GAL!D8` (saldo **inicial**); `E = Físico − Kardex` | Corte inconsistente entre familias **[E/H]**; título dice "OCTUBRE DEL 2025" con fechas nov-2026 |
| 2 | `Catalog CC` | sí | Centros de costo, transacciones, tipos de producto | — | Códigos repetidos; filas 497-1116 residuales |
| 3 | `Cat. Prod` | sí | Maestro de productos | `A28 = "SEM"&A5` | Ver §2.4 |
| 4 | `Movimientos` | sí | Libro mayor | Ver §4.1 | 5 321 filas reales; filas 5 323-9 337 sólo con fórmulas arrastradas |
| 5 | `ALA` | sí | Kardex de alambrón + tabla de requisas en toneladas + evaluación de certificados | `J = E+F−H+G−I`; `K = H−G` (consumo neto) | `I` usa destino 17 inexistente; tabla `K5:X` con `Q6 = #REF!` |
| 6 | `TRE` | sí | Kardex SEM de trefilado (filas 8-61), trefilado corrugado (65-76), retrefilado (80-120), rollo quintaleado (124-128) | `D` SI, `E/F` producción turno A/B, `H:O` devoluciones por planta, `Q:AH` salidas por destino, `AJ = D+G+P−AI` | Producción sólo cuenta filas con turno A/B |
| 7 | `GAL` | sí | Kardex SEM de galvanizado primera, segunda, duro, regalvanizado | Igual que TRE; `H = G/45.36` (qq) | 602 `#REF!` en `AE55:AK86`; saldos negativos por importados sin turno |
| 8 | `ROL-REC` | oculta | Rollos de 100 lb y recocido | `N = (J−K) − M` (diferencia rollo); `AK = AD − AF − AI − AJ` | Rangos truncados a fila 1 652 y 5 086 |
| 9 | `CP ZN` | sí | Capa de zinc real vs teórica | `G = F − E`; `M = I/(F/1000)`; `N49 = F47/1000*13` | Teórico 13 kg Zn/t **[H]** |
| 10 | `CLA-GRA` | oculta | Clavos y grapas (entradas de trefilado/retrefilado, PT, devoluciones, desperdicio) | `T = N − O − R` | `#REF!` en `D9`; rangos truncados a 1 652/1 657 |
| 11 | `PUA-MAL` | oculta | Púas y malla ciclón | `AA = T − U − Y − Z`; `S = U*0.8` | 20 `#REF!`; rango truncado a 1 652 |
| 12 | `VAR-MES` | oculta | Varillas lisas/corrugadas y malla electrosoldada | `T = L + M − P + S` | `H26 = 190/2` fijo; 6 `#REF!` |
| 13 | `DIF SEM` | sí | Diferencia producción real vs informada en plantas de semielaborado | `E = B − C − D`; `G = F − E`; `H = "A FAVOR"/"EN CONTRA"` | Ver §4.4 |
| 14 | `Bal. Mat.` | oculta | Balance de materiales en kg y t | `C6 = SUM(B7:B21)` | 17 `#REF!`, título roto (`A2`) — **no usable** |
| 15 | `DIF PT` | sí | Igual que DIF SEM para plantas de producto terminado | `B8 = TRE!S62+TRE!S121+TRE!S129` | Compara periodos distintos (ver §5) |
| 16 | `Prod. Mes` | sí | Producción del mes en kg y t | `C9 = 'DIF PT'!F8`; `G9 = 'DIF SEM'!F8` | Toma la producción *informada* |
| 17 | `CONS` | sí | Consumo aplicado y por aplicar (SEM y PT) | `G = E − F` (sal−dev); `I = E − F − H` (por aplicar) | Periodo **16-21 nov**; `H` "SISTEMA" tecleado; `H32 = 2964+823+9412` |
| 18 | `DES` | sí | Desperdicio por planta y tipo | `SUMIFS(... F="13", M="E")` | Registros con fecha 01-nov y 09-nov; 5 filas con peso 0 |
| 19 | `SEG1` | oculta | Seguimiento de galvanizado enviado a segunda (15.12) | `F = C − E`; `H = F − D` | Periodo **01-nov-2025 → 21-nov-2026** |
| 20 | `CONSTT` | oculta | Copia de `CONS` | igual a CONS | Periodo **nov-2025** |
| 21 | `SEG` | oculta | Existencias de segunda (púas y malla) en unidades y kg | `G = SUM(D:E) − F` | Rangos truncados a 2 088 y 101; `M` suma columna J vacía |
| 22 | `Informe 4` | oculta | Traslado de semielaborados de trefilado | `E = B + C − D`; `O = E − N` | Encabezado "MAYO 2021"; 17 `#REF!` — **obsoleta** |

---

## 4. Reglas de negocio y fórmulas

### 4.1 Hoja `Movimientos` (columna por columna)

| Col. | Campo | Fórmula / origen | Regla de negocio |
|---|---|---|---|
| A | Base (Id KARDEX) | tecleado | Producto + planta implícita; prefijo `SEM` = sale de la bodega SEM |
| B | Prefijo | `=MID(A2,1,3)` | Abreviatura de planta |
| C | Código contable | `=VLOOKUP(A,'Cat. Prod'!A:D,2,0)` | **[V]** |
| D | Origen | `=IF(M="S"…"F", VLOOKUP(B,'Catalog CC'!$A$7:$B$44,2,0))` | Centro del prefijo. **[E]** el rango llega a la fila 44: `AMA` (19) y `END` (20) no se resuelven como origen |
| E | Bodega | tecleado | Destino por abreviatura (SEM, DES, PT o planta en las `S`) |
| F | Destino | `=VLOOKUP(E,'Catalog CC'!$A$7:$B$51,2,0)` | **[V]** |
| G | Descripción | `VLOOKUP` | **[V]** |
| H | N. | número correlativo del producto (`Cat. Prod!H`) | Sirve para validar el par (col. S) |
| I | Maq | tecleado | Sólo TRE y RET (99 % de sus `E`) |
| J, K | (sin encabezado) | vacías | `SEG!M` espera unidades en J **[E]** |
| L | Turn | A / B | GAL, RET, TRE (99 %), ROL (90 %); ALA e IMP casi nunca |
| M | Trans | I/E/S/D/T/F | §2.2 |
| N | Fecha | fecha de documento (sin hora) | Los periodos se filtran por N |
| O | Peso (kg) | neto en kg | Unidad única del KARDEX |
| P | Cert. | número de certificado | Identidad de la bobina |
| Q | Repite | `=COUNTIF(P:P,P)` | 2 = par cerrado; 1 = abierto |
| R | Dif. | si Repite=2: `ΣO(S) − ΣO(E) − ΣO(I) − ΣO(D)` del certificado | **Control de peso del par**: debe ser 0. 60 filas con `"="&#REF!` como criterio (filas 942…) **[E]** |
| S | Num | igual a R pero sumando `H` | **Control de producto del par**: debe ser 0 |
| T | TRE | `IF(AND(M="S",B="SEM"),0,…)` con comparaciones de texto `<"SEM"`, `<"DES"` | Siempre 0 en el periodo; lógica obsoleta **[H]** |

### 4.2 Fórmulas de las hojas de kardex por planta (TRE, GAL, y equivalentes)

Para cada código contable `c` y periodo `[F1, F2]`:

```
SaldoInicial(c)  = Σ O  donde C=c, F="01", M="I", N < F1                    [V con limitación]
Producción(c,t)  = Σ O  donde C=c, F="01", M="E", L=t, F1 ≤ N ≤ F2          [E: excluye E sin turno]
Devolución(c,p)  = Σ O  donde C=c, D=p,    M="D", F1 ≤ N ≤ F2
Salida(c,d)      = Σ O  donde C=c, D="01", M="S", F=d, F1 ≤ N ≤ F2
SaldoFinal(c)    = SaldoInicial + ΣProducción + ΣDevolución − ΣSalida        (TRE!AJ8, GAL!AP8)
```

- **Limitación del saldo inicial**: sólo suma filas `I`; no arrastra `E/S/D` anteriores a `F1`. Funciona porque cada mes se vuelve a cargar el saldo como filas `I`, pero si `F1` se mueve dentro del mes (como en `CONS`, 16-nov) el saldo es incorrecto. El sistema debe calcular saldos por acumulación, no por filas `I`.
- **Turno obligatorio de facto**: GAL!E/F y TRE!E/F filtran `L="A"` o `L="B"`. Las 78 entradas `IMP` sin turno no se suman, por eso `GAL!AP50 = −10 443` y `GAL!AP51 = −25 041` (galvanizado importado `05-02-0043/0044`). En los datos reales esos productos no están en negativo.

### 4.3 Rendimiento y zinc (`CP ZN`)

```
Disponible        = Salidas de trefilado a GAL − Devoluciones de GAL          (E5)
Producción        = Galv. primera + Galv. segunda del mismo calibre           (F5 = GAL!G8 + GAL!G55)
Capa Zn real (kg) = Producción + Quemado − Disponible                         (I5)
kg Zn por tonelada= Capa real / (Producción / 1000)                           (M5)
Zn teórico total  = Producción total / 1000 × 13                              (N49)   [H: 13 kg/t]
```

### 4.4 Diferencias por planta (`DIF SEM`, `DIF PT`)

```
A Recepción   = salidas de SEM hacia la planta
B Devolución  = devoluciones de la planta
C Merma       = desperdicio reportado (DES) − ajustes (DIF SEM!D8 = DES!D8+D9+D11+D12 − TRE!P78)
D Real        = A − B − C
E Informada   = producción E a SEM (semielaborado) o T a PT (terminado)
Diferencia    = E − D   → "A FAVOR" si ≥ 0, "EN CONTRA" si < 0
```

Valores del periodo (kg): trefilado −12 357, retrefilado −3 952, rollo qq −14, galvanizado −12 108 (total SEM −28 431). En PT: total −353 513.

### 4.5 Consumo aplicado y por aplicar (`CONS`)

```
SAL-DEV   = Salidas de SEM a la planta − Devoluciones          (G)
SISTEMA   = consumo ya aplicado en el sistema contable (tecleado)(H)
APLICAR   = SAL-DEV − SISTEMA                                   (I)
```

Es la conciliación con el ERP/contabilidad: lo que la planta consumió físicamente y aún no se ha descargado contablemente.

### 4.6 Inventario físico (`N Lev Fis`)

`Diferencia = Físico − Kardex` por código contable y familia. El físico se teclea.

### 4.7 Clasificación de fórmulas

| Estado | Casos |
|---|---|
| **[V] Válidas para convertir en regla** | Saldo por acumulación (TRE!AJ, GAL!AP, ALA!J); control de par por certificado (Movimientos!R/S); consumo neto `S − D` (ALA!K, CONS!G); producción real vs informada (DIF SEM/PT, una vez alineados los periodos); capa de zinc (CP ZN); conversión qq/lb; por aplicar (CONS!I); físico vs kardex |
| **[E] Dañadas o defectuosas** | 668 `#REF!` (GAL 602, PUA-MAL 20, Bal. Mat. 17, Informe 4 17, VAR-MES 6, CLA-GRA 5, CP ZN 1); rangos truncados (§5.1); filtro por turno que excluye movimientos; `Movimientos!D` con rango hasta fila 44; `ALA!E39` y `E42` apuntan ambas a la fila 21; `ALA!E45` apunta a la fila 30 vacía; `N Lev Fis` mezcla saldo final y saldo inicial |
| **[H] Hipótesis a confirmar** | destino 17; teórico 13 kg Zn/t; `PUA-MAL!S9 = U9*0.8`; `Cat. Prod!G186 = 22.046` para QQ; columna `Movimientos!T`; constantes tecleadas `CONS!H32`, `GAL!K455 = 280+150`, `PUA-MAL!O67 = 12234+318`, `VAR-MES!H26 = 190/2` |

---

## 5. Revisión de cálculos y errores

### 5.1 Rangos `SUMIFS` truncados (los datos llegan a la fila 5 322; algunas fórmulas se detienen antes)

| Hoja | Rango hasta fila | Celdas | Impacto medido en el periodo |
|---|---|---|---|
| `PUA-MAL` (D, L) | 1 652 | 420 | Salidas de galvanizado a púas: 393 357 kg reales; **306 499 kg (221 movimientos) quedan fuera** |
| `CLA-GRA` (D, H, P, O) | 1 652 / 1 657 / 5 086 | 143 | Salidas a clavos: 172 262 kg reales; **124 048 kg fuera** |
| `ROL-REC` (D, I, AG) | 1 652 / 5 086 | 264 | Salidas a recocido: 80 058 kg reales; **61 689 kg fuera** |
| `SEG` (todas) | 2 088 / 101 | 2 052 | Las 24 filas `T` (802 696 kg) y las `S` a segunda posteriores a la fila 2 088 **no se cuentan** |
| `ALA` (E) | 4 066 | 105 | Sin impacto hoy (las `I` están arriba); riesgo futuro |

`DIF PT` no hereda el error porque toma la recepción de `TRE`/`GAL` (rangos completos), pero las hojas de detalle por planta sí lo tienen.

### 5.2 Certificados

| Situación | Casos | Tratamiento propuesto |
|---|---|---|
| Certificado repetido legítimamente (entrada + salida) | 2 356 | **Es la regla**, no un duplicado. El sistema debe permitirlo y exigirlo |
| Certificado abierto (sólo E/I/D) | 526 (445 E/I + 10 D… ver §1.2) | Existencia en SEM |
| Más de 2 apariciones | 0 | Si ocurre (p. ej. E→S→D→S en el mismo mes) el control `Repite=2` del Excel deja de funcionar; el sistema debe modelarlo como historial de estados |
| Salida con fecha anterior a la entrada | 5 (certs 290733, 290788, 290871, 291892, 291893) | Bloquear o exigir justificación; probablemente error de digitación de fecha |
| Movimientos sin certificado | 83: 44 desperdicios, 24 `T`, 15 `E` de GAL a SEM | Desperdicio y `T` no llevan certificado por naturaleza; las 15 `E` de GAL sí deberían **[H]** |
| Peso 0 | 5 (desperdicios `TREDREC`, `RETDRE`, `MALDVI`) | Rechazar peso 0 |

### 5.3 Periodos distintos entre reportes

| Reporte | Periodo en el libro |
|---|---|
| ALA, TRE, GAL, ROL-REC, CLA-GRA, PUA-MAL, VAR-MES, DES, SEG, CP ZN | 01-nov-2026 → 21-nov-2026 |
| `CONS` | **16-nov-2026 → 21-nov-2026** |
| `CONSTT` | **01-nov-2025 → 30-nov-2025** |
| `SEG1` | **01-nov-2025 → 21-nov-2026** |
| `N Lev Fis` | título "Octubre 2025", fechas nov-2026 |
| `Informe 4` | "Mayo 2021" |
| Filas `T` (producción PT informada) | sólo 07-nov y 14-nov |
| Filas `DES` | 01-nov y 09-nov |

Consecuencia: `DIF PT` compara recepciones hasta el 21-nov contra producción informada hasta el 14-nov. Los −353 513 kg "en contra" no son merma real; una gran parte es producción aún no informada. El sistema debe comparar sólo **periodos cerrados y homogéneos**, o mostrar "pendiente de informar".

### 5.4 Productos con código contable compartido

- En `Cat. Prod`: `06-05-0011` y `06-05-0015` (§2.4).
- En `Catalog CC`: 00 (ALA/IMP), 05 (GAL/REG), 08 (ROL/ALT/ALG/ALR).
- Los `SEM…` comparten código con su base **por diseño**.

Regla: la clave técnica debe ser el **Id KARDEX** (o un id interno), y el código contable un atributo que puede repetirse; los reportes contables agrupan por código, los operativos por Id.

---

## 6. Matriz de comparación KARDEX ↔ sistema actual

Archivos revisados: `backend/src/main/resources/db/migration/V1…V4`, `pesaje/PesajeServicio.java`, `produccion/ProduccionServicio.java`, `produccion/Tolerancia.java`, `produccion/Totales.java`, `catalogo/*`, `comun/Planta.java`, `documento/DocumentoController.java`, controladores REST, `front/js/reportes*.js`, `README.md`.

| # | Funcionalidad del KARDEX | Estado en el sistema | Evidencia en código | Acción |
|---|---|---|---|---|
| 1 | Captura de peso desde báscula, neto en kg, trazabilidad de lectura | **Existe y funciona** | `pesaje` (V1, V4: `lectura_id`, `modelo_captura`), `bascula/*` | Conservar |
| 2 | Certificado por pesaje (PDF, folio) | **Existe** (folio `CP-000001`) | `DocumentoController`, `seq_folio` | Conservar; vincular al certificado de bobina |
| 3 | Número de certificado como **identidad de bobina** reutilizada entre movimientos | **Parcial** | `pesaje.codigo_bobina` texto libre, sin unicidad ni estado (`ix_pesaje_bobina` es índice simple) | Nueva entidad `certificado` |
| 4 | Salida de SEM **sin pesaje nuevo** | **No existe / necesita corrección** | `ck_pesaje_pesos` exige `peso_bruto > 0`; ENTRADA exige báscula (`PesajeServicio.crear`) | Permitir consumo por certificado |
| 5 | Maestro de productos con Id KARDEX, código contable, calibre, tipo, UM, peso/unidad | **No existe** | `producto(nombre, observaciones)` con 5 semillas genéricas | Ampliar |
| 6 | Centros de costo / plantas / bodegas con código | **Parcial** | `area(nombre)` sin código; semilla "Refinado" | Ampliar `area` → `centro_costo` |
| 7 | Tipos de movimiento I/E/S/D/T/F | **No existe** | `TipoPesaje` sólo ENTRADA/SALIDA dentro de una producción | Nuevo libro de movimientos |
| 8 | Existencias por producto y bodega | **No existe** | — | P0 |
| 9 | Existencias por bobina (certificados abiertos) | **No existe** | — | P0 |
| 10 | Saldo inicial / cierre de periodo | **No existe** | — | P1 |
| 11 | Turno y máquina | **No existe** | (las coincidencias de "turno" en el código son UI) | P0 |
| 12 | Producción por planta y turno | **Parcial** | `produccion` con área proceso/destino y totales (`Totales.java`), sin turno ni máquina ni movimiento a bodega | Extender |
| 13 | Merma por proceso | **Parcial** | `Tolerancia.mermaPct` por orden (2 %); no registra desperdicio como producto ni bodega DES | P1 |
| 14 | Desperdicio clasificado (óxido, amarras, alambre, etc.) | **No existe** | — | P1 |
| 15 | Devoluciones de planta | **No existe** | — | P1 |
| 16 | Producto terminado informado (`T`) | **No existe** | — | P1 |
| 17 | Conversión kg ↔ qq ↔ lb ↔ unidades | **Parcial** | `unidad_medida` sin factor; `pesaje.cantidad` tecleada (V2/V3) | P1 |
| 18 | Diferencia real vs informada por planta | **No existe** | — | P2 |
| 19 | Consumo aplicado y por aplicar | **No existe** | — | P2 |
| 20 | Inventario físico vs kardex | **No existe** | — | P1 |
| 21 | Capa de zinc | **No existe** | — | P2 |
| 22 | Balance de materiales | **No existe** (y la hoja está rota) | — | P2, requiere definición |
| 23 | Auditoría, anulación sin borrado, roles | **Existe y funciona** | `auditoria`, `anulado_*`, `rol_permiso` | Reutilizar en movimientos |
| 24 | Reportes PDF de pesajes por fecha/producto | **Existe** | `PesajeController` filtros `desde/hasta/productoId`, `reportes-pdf.js` | Extender a kardex |
| 25 | Validación "la salida no pesa más que la entrada" | **Existe** (por producción) | `ProduccionServicio.validarSalida` | Mantener; añadir validación de par por certificado |
| 26 | Zona horaria de planta | **Existe** | `Planta.ZONA = America/Managua` | Usar para fecha de movimiento |

**Lo que ya está desarrollado y no hay que volver a proponer:** captura certificada desde la báscula (conectada, simulador, manual de contingencia), folio y PDF del certificado/ticket, órdenes de producción con entrada/salida y cierre automático, cálculo de merma con tolerancia configurable y cierre forzado justificado, corrección limitada y anulación con motivo, auditoría, usuarios/roles/permisos y catálogos básicos desactivables.

---

## 7. Módulos nuevos y modificaciones

### M1 · Maestro de productos y centros de costo (P0)

- **Problema:** hoy no se puede saber a qué código contable, planta ni calibre corresponde un pesaje.
- **En INCASA:** el producto se elige por Id KARDEX (`TRE14`) o por código; el sistema muestra descripción, familia y UM. Los Id `SEM…` **no se crean** como productos: se importan como alias que resuelven a la bodega SEM.
- **Datos que conserva:** Id KARDEX, código contable, descripción, SAE, UM, peso por unidad, número correlativo, abreviatura y código de centro.
- **Validaciones:** Id único; código contable con formato `\d\d-\d\d-\d{4}` (permitir repetido con advertencia); el centro del código debe coincidir con la familia salvo excepción documentada.
- **Pantallas:** catálogo de productos (búsqueda, filtros por familia/tipo), catálogo de centros, importador desde `Cat. Prod`/`Catalog CC` con reporte de rechazos (filas residuales, duplicados).
- **API:** `GET/POST/PUT /api/productos`, `GET /api/centros`, `POST /api/importaciones/catalogo`.
- **Relación con pesaje:** `produccion.producto_id` y el futuro `movimiento.producto_id` apuntan a este maestro.

### M2 · Certificado de bobina (P0)

- **Problema:** el número que hoy se teclea como `codigo_bobina` no se valida ni tiene estado; INCASA usa el certificado como identidad para todo el recorrido.
- **En INCASA:** al pesar la salida de una planta (lo que hoy es `pesaje SALIDA`) se emite el certificado; ese número es el que la planta siguiente consume.
- **Validaciones:** número único; un certificado sólo puede estar en una bodega a la vez; no se consume si no está `EN_EXISTENCIA`; el consumo hereda peso y producto (Dif = 0, Num = 0); fecha de consumo ≥ fecha de entrada; si se re-pesa, la diferencia se registra y se valida contra tolerancia.
- **Migración de numeración:** admitir números heredados (217699–297653) y decidir si el folio `CP-` nuevo reemplaza o convive (pregunta Q1).

### M3 · Libro de movimientos e inventario (P0)

- **Problema:** es el núcleo del KARDEX y no existe.
- **Tipos:** `SALDO_INICIAL (I)`, `ENTRADA_PRODUCCION (E)`, `SALIDA_A_PLANTA (S)`, `DEVOLUCION (D)`, `TERMINADO (T)`, `DESPERDICIO (E→DES)`, `AJUSTE_FISICO`, más `TRASLADO` si INCASA lo confirma.
- **Reglas de origen/destino** (validadas en servidor):

| Tipo | Origen | Destino | Certificado | Pesaje |
|---|---|---|---|---|
| I | planta del producto | SEM | sí (heredado) | no |
| E | planta productora | SEM | nace aquí | **sí** |
| S | SEM | planta / consumo 15.x / venta / segunda / amarra | obligatorio, en existencia | **no** (opcional re-pesaje) |
| D | planta | SEM | sí | sí o heredado (Q3) |
| T | planta PT | PT | no | no (cantidad informada) |
| DES | planta | DES | no | sí, peso > 0 |

- **Inventario:** vista/tabla de existencias por (producto, bodega) y por certificado; saldo = SI + E + D − S, calculado por acumulación, nunca sólo por filas `I`.
- **Pantallas:** registrar movimiento (con lector de certificado), existencias por bodega, kardex por producto (detalle cronológico), bobinas en existencia.
- **API:** `POST /api/movimientos`, `GET /api/movimientos?producto&centro&tipo&desde&hasta&turno`, `GET /api/existencias`, `GET /api/certificados/{n}`.
- **Relación con pesaje:** un pesaje vigente genera exactamente un movimiento `E`/`D`/`DES`; anular el pesaje anula el movimiento si el certificado no fue consumido.

### M4 · Producción por planta, turno y máquina (P0 los campos, P1 los reportes)

- Añadir `turno` (A/B) y `maquina_id` a la producción o al pesaje de salida; obligatorios en TRE, RET, GAL, ROL (evidencia de uso), opcionales en el resto (Q4).
- Reemplazar "área de proceso/destino" por centros de costo codificados.
- La "ENTRADA" de una producción pasa a ser **consumo de certificados** (movimiento `S`), con pesaje opcional.

### M5 · Devoluciones, desperdicios y producto terminado (P1)

- Devolución con motivo, certificado y planta.
- Desperdicio por tipo (catálogo `XX-06-…`/`02-04-…`), por planta y periodo, peso > 0.
- Registro de `T` (producción informada de PT) con cantidad en unidades de presentación y kg calculados con el factor del producto.

### M6 · Periodos, cierre y saldos iniciales (P1)

- Periodo mensual con estado ABIERTO/CERRADO; al cerrar se genera el saldo inicial del siguiente (por producto y por certificado), reemplazando la carga manual de filas `I`.
- Bloqueo de movimientos con fecha en periodo cerrado (salvo permiso de corrección).

### M7 · Inventario físico (P1)

- Conteo por fecha de corte, por bodega/familia; diferencia `Físico − Kardex` con el saldo **a la misma fecha de corte**; generación opcional de `AJUSTE_FISICO` aprobado.

### M8 · Conciliaciones y reportes (P2)

- Diferencias por planta (real vs informada) con periodos idénticos y estado "pendiente de informar".
- Consumo aplicado y por aplicar: captura o importación del consumo contabilizado (`SISTEMA`).
- Capa de zinc, rendimiento por planta/calibre/máquina/turno.
- Producción del mes en kg y t; seguimiento de segunda.
- Exportación a Excel con el formato de las hojas actuales.

---

## 8. Diseño propuesto

### 8.1 Base de datos (SQL Server, migraciones Flyway V5+)

```sql
-- V5: catálogo contable
centro_costo (id PK, abreviatura NVARCHAR(8) UNIQUE, codigo NVARCHAR(6) NOT NULL,  -- no único
              nombre, clase CHECK IN ('BODEGA','PLANTA','CONSUMO','DESTINO'), activo)
tipo_producto (codigo CHAR(2) PK, nombre)                                          -- 01..07
producto  ADD id_kardex NVARCHAR(20) UNIQUE, codigo_contable NVARCHAR(12),
              centro_costo_id FK, tipo_producto CHAR(2) FK, calibre NVARCHAR(12),
              sae NVARCHAR(10), unidad_presentacion_id FK, kg_por_unidad DECIMAL(10,3),
              numero_kardex INT
producto_alias (alias NVARCHAR(24) PK, producto_id FK, centro_origen_id FK)        -- 'SEMTRE14' → TRE14 + SEM
unidad_medida ADD factor_a_kg DECIMAL(12,5) NULL                                   -- qq = 45.36

-- V6: operación
maquina (id PK, codigo INT, centro_costo_id FK, activa, UNIQUE(codigo, centro_costo_id))
certificado (id PK, numero NVARCHAR(20) UNIQUE, producto_id FK, peso_kg DECIMAL(9,1),
             centro_actual_id FK NULL, estado CHECK IN ('EN_EXISTENCIA','CONSUMIDO','ANULADO'),
             origen CHECK IN ('PESAJE','SALDO_INICIAL','IMPORTACION'),
             pesaje_id FK NULL, creado_en)
movimiento (id PK, tipo CHECK IN ('I','E','S','D','T','DES','AJ'),
            fecha DATE, periodo_id FK, producto_id FK,
            centro_origen_id FK, centro_destino_id FK,
            peso_kg DECIMAL(10,1) CHECK (peso_kg > 0), cantidad DECIMAL(12,2) NULL, unidad_id FK NULL,
            certificado_id FK NULL, pesaje_id FK NULL UNIQUE, produccion_id FK NULL,
            maquina_id FK NULL, turno CHAR(1) NULL CHECK IN ('A','B'),
            documento NVARCHAR(40) NULL, creado_por, creado_en, anulado_en, anulado_por, motivo_anulacion)
  INDEX (producto_id, fecha), (certificado_id), (centro_destino_id, tipo, fecha)
  CHECK ((tipo IN ('E','S','D','I') AND certificado_id IS NOT NULL) OR tipo IN ('T','DES','AJ'))  -- sujeto a Q2

-- V7: control
periodo (id PK, anio, mes, desde, hasta, estado, cerrado_por, cerrado_en, UNIQUE(anio,mes))
saldo_periodo (periodo_id, producto_id, centro_id, kg, cantidad, PK compuesta)
conteo_fisico (id, fecha_corte, centro_id, estado) + conteo_fisico_detalle (producto_id, kg_fisico, kg_kardex)
consumo_contable (periodo_id, centro_id, producto_id, kg_aplicado, fuente, importado_en)
```

Vistas: `v_existencia_producto` (Σ por producto/centro), `v_existencia_certificado` (certificados `EN_EXISTENCIA`), `v_kardex_planta` (columnas equivalentes a TRE/GAL).

### 8.2 Backend (paquetes nuevos en `ni.com.incasa.pesaje`)

| Paquete | Clases | Responsabilidad |
|---|---|---|
| `catalogo` (ampliado) | `CentroCosto`, `TipoProducto`, `Maquina`, `ProductoAlias`, `ImportadorCatalogo` | Maestro e importación desde Excel |
| `inventario` | `Movimiento`, `TipoMovimiento`, `MovimientoServicio`, `ReglasMovimiento`, `ExistenciaConsulta`, `MovimientoController` | Libro mayor, validación de origen/destino, saldos |
| `certificado` | `Certificado`, `CertificadoServicio`, `CertificadoController` | Emisión, consumo, estados, control Dif/Num |
| `periodo` | `Periodo`, `CierreServicio` | Cierre y saldo inicial |
| `conciliacion` | `ConteoFisico`, `ConsumoContable`, `DiferenciaPlantaConsulta`, `ZincConsulta` | Reportes P1/P2 |

Cambios en lo existente:
- `PesajeServicio.crear`: al guardar una SALIDA de producción, emitir `certificado` + `movimiento E` en la misma transacción. Mantener intactas las validaciones de peso.
- `ProduccionServicio`: la "entrada" acepta **consumo de certificados** (`movimiento S`) en lugar de, o además de, un pesaje de ENTRADA. `validarSalida` usa como base el peso de los certificados consumidos.
- `pesaje.codigo_bobina` → FK opcional a `certificado` (mantener la columna texto durante la transición).
- Permisos nuevos: `REGISTRAR_MOVIMIENTOS`, `CERRAR_PERIODO`, `INVENTARIO_FISICO`, `VER_INVENTARIO`.

### 8.3 Frontend (`front/js`)

| Vista | Contenido |
|---|---|
| `vista-movimientos.js` | Formulario por tipo, lector/teclado de certificado con autocompletar producto y peso, validaciones en línea |
| `vista-existencias.js` | Existencias por bodega/familia y bobinas en existencia, exportar |
| `vista-kardex.js` | Kardex por producto y por planta (equivalente a TRE/GAL) con periodo |
| `vista-periodos.js` | Cierre de mes, saldo inicial |
| `vista-fisico.js` | Captura de conteo y diferencias |
| `vista-producciones.js` (cambio) | Selección de turno y máquina; "Consumir bobina" por certificado sin pesar |
| `vista-reportes.js` (cambio) | Diferencias por planta, consumo por aplicar, zinc, producción del mes |

### 8.4 Migración de datos desde el Excel

1. Catálogos: `Cat. Prod` filas 5-~1 110 y `Catalog CC` filas 7-46; descartar residuos.
2. Saldo inicial: certificados abiertos al cierre (526 con 545 089 kg + 1 578 kg sin certificado) como `I` con origen `IMPORTACION`.
3. Opcional: cargar los 5 321 movimientos de noviembre como histórico para validar que los reportes del sistema reproducen las cifras correctas del Excel (las que no dependen de fórmulas dañadas).

---

## 9. Plan de implementación por fases

### P0 · Registro correcto de materiales, pesajes, certificados, movimientos y existencias

| Paso | Cambio técnico | Depende de |
|---|---|---|
| P0.1 | V5: `centro_costo`, `tipo_producto`, ampliación de `producto`, `producto_alias`, `factor_a_kg` | — |
| P0.2 | Importador de catálogos desde el Excel con reporte de rechazos | P0.1 |
| P0.3 | V6: `maquina`, `certificado`, `movimiento`; servicio y reglas de origen/destino | P0.1 |
| P0.4 | Integrar `PesajeServicio`/`ProduccionServicio`: salida → certificado + `E`; entrada → consumo de certificado (`S`) sin pesaje obligatorio | P0.3, Q1, Q3 |
| P0.5 | Turno y máquina en producción/pesaje | P0.3, Q4 |
| P0.6 | Existencias por producto y por certificado (vistas + pantallas) | P0.3 |
| P0.7 | Carga de saldo inicial desde certificados abiertos | P0.2, P0.3 |

### P1 · Producción, consumos, devoluciones, desperdicios e inventario físico

| Paso | Cambio | Depende de |
|---|---|---|
| P1.1 | Devoluciones y desperdicios con catálogo de tipos | P0.3 |
| P1.2 | Registro `T` con conversión unidades ↔ kg | P0.1, Q6 |
| P1.3 | Periodos y cierre mensual con saldo inicial automático | P0.6 |
| P1.4 | Kardex por planta (equivalente a TRE/GAL/ALA) | P0.6, P1.1 |
| P1.5 | Inventario físico con fecha de corte única | P1.3 |
| P1.6 | Merma por planta = recepción − devolución − desperdicio, conectada a la tolerancia actual | P1.1 |

### P2 · Reportes avanzados y conciliaciones

| Paso | Cambio | Depende de |
|---|---|---|
| P2.1 | Diferencia real vs informada (DIF SEM / DIF PT) sobre periodos cerrados | P1.2, P1.3 |
| P2.2 | Consumo aplicado y por aplicar (importar `SISTEMA`) | P1.3, Q8 |
| P2.3 | Capa de zinc y rendimiento por calibre/máquina/turno | P1.4, Q7 |
| P2.4 | Seguimiento de segunda, producción del mes, balance de materiales | P1.4, Q9 |
| P2.5 | Exportación a Excel con formato de las hojas actuales | P1.4 |

---

## 10. Riesgos, inconsistencias y preguntas para INCASA

### 10.1 Riesgos

1. **Cambiar la numeración del certificado** rompe la trazabilidad con bobinas físicas ya etiquetadas. Mitigación: aceptar números heredados.
2. **Reproducir el Excel tal cual** importaría los rangos truncados, el filtro por turno y la mezcla de periodos. Mitigación: validar el sistema contra cifras recalculadas desde `Movimientos`, no contra las hojas.
3. **Códigos contables repetidos** pueden duplicar o mezclar saldos si se usan como clave.
4. **Doble pesaje en planta**: si se obliga a pesar la entrada (comportamiento actual) aparecerán diferencias contra el certificado que hoy no existen (Dif = 0 en el 100 % de los pares).
5. La producción PT se informa semanal; los reportes diarios mostrarán diferencias falsas si no se modela "pendiente de informar".

### 10.2 Preguntas a confirmar

| # | Pregunta | Por qué |
|---|---|---|
| Q1 | ¿El número de certificado (6 dígitos) lo genera la báscula, un talonario o el ERP? ¿El sistema debe emitirlo o recibirlo? | Define M2 y la relación con el folio `CP-` |
| Q2 | ¿Las devoluciones (`D`) se pesan de nuevo o reutilizan el peso del certificado? ¿Las 15 entradas de GAL sin certificado son correctas? | Regla de M3 |
| Q3 | Cuando una planta recibe una bobina de SEM, ¿se re-pesa alguna vez? ¿Qué tolerancia de diferencia aceptan? | Pesaje opcional en `S` |
| Q4 | ¿Turno y máquina son obligatorios en qué plantas? ¿Existen más de dos turnos? | ALA/IMP no los registran |
| Q5 | ¿Qué es el destino **17** ("Préstamo" en ALA, "Venta" en GAL, salidas en SEG)? | No existe en `Catalog CC` |
| Q6 | Factores de conversión oficiales: qq = 45.36 kg; ¿por qué `Cat. Prod!G186` usa 22.046 para QQ? ¿Unidades por rollo/atado/caja por producto? | Conversión en `T` y PT |
| Q7 | ¿13 kg de zinc por tonelada es el teórico vigente? ¿Varía por calibre? | `CP ZN!N49` |
| Q8 | ¿De qué sistema sale la columna "SISTEMA" de `CONS` y con qué frecuencia se aplica el consumo? | Integración contable |
| Q9 | ¿`Bal. Mat.`, `Informe 4`, `CONSTT` y `SEG1` siguen en uso? | Están dañadas u obsoletas |
| Q10 | ¿`06-05-0011` y `06-05-0015` deben tener dos códigos distintos? | Código compartido |
| Q11 | ¿La fecha de corte del inventario físico es fin de mes (saldo final) o inicio (saldo inicial)? | `N Lev Fis` usa ambos |
| Q12 | ¿Qué significa el tipo de producto `07` y el uso de `04` para desperdicio de trefilado? | Clasificación |
| Q13 | ¿Existen traslados entre bodegas distintas de SEM (p. ej. planta a planta directo)? | No aparecen en el periodo; no se diseñan sin evidencia |
| Q14 | ¿`PUA-MAL!S9 = U9*0.8` representa un factor de rendimiento o algo distinto? | Fórmula sin documentar |

---

### Anexo A · Cifras de control del periodo (para validar el sistema)

| Concepto | Valor |
|---|---|
| Movimientos reales | 5 321 (I 468 · E 2 334 · S 2 356 · D 139 · T 24) |
| Certificados distintos | 2 882 (2 356 pares · 526 abiertos) |
| Pares con diferencia de peso o producto | 0 |
| Existencia SEM | 546 667 kg (545 089 por certificado + 1 578 sin certificado) |
| Entradas de alambrón (ALA!F31) / salidas a trefilado (ALA!H31) | 1 165 419 kg / 1 164 344 kg |
| Producción trefilado informada (TRE!G62) | 1 133 455 kg |
| Diferencia SEM total (DIF SEM!G16) | −28 431 kg |
| Producción PT informada (DIF PT!F21) | 802 696 kg (sólo hasta 14-nov) |
