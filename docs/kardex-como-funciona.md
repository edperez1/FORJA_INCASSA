# Cómo funciona el KARDEX de INCASA y cómo queda en el sistema

## 1. Para qué usa INCASA el Excel KARDEX

Es el control de inventario de producción en kilos: qué entra, qué sale, qué hay y si las plantas rinden lo que dicen.

1. **Catálogos** (hojas *Catalog CC* y *Cat. Prod*): los centros (bodegas, plantas, destinos) y los productos con su Id y su código contable `CC-TT-NNNN`.
2. **Movimientos**: la única hoja donde se teclea a diario. Cada fila es una bobina o un lote: Base (Id del producto), Bodega (a dónde va), Trans (I, E, S, D, T), Fecha, Peso, Turno, Máquina y Cert. (el número de la etiqueta).
   - `I` saldo inicial · `E` la planta entrega a la bodega · `S` la bodega entrega a una planta · `D` la planta devuelve · `T` producto terminado · `E` con bodega DES = desperdicio.
   - El prefijo `SEM` en la Base (`SEMGALP10`) significa que la bobina sale de la bodega SEM.
   - Repite, Dif. y Num comprueban que cada bobina salió con el mismo peso y producto con que entró.
3. **Hojas por familia** (ALA, TRE, GAL…): fórmulas que suman Movimientos por producto: saldo inicial + producción turno A y B + devoluciones − salidas por destino = saldo final.
4. **Controles**: *DIF SEM* y *DIF PT* (producción real contra informada), *Prod. Mes*, *CONS* (consumo aplicado y por aplicar), *CP ZN* (capa de zinc), *DES* (desperdicio por planta) y *N Lev Fis* (conteo físico contra el KARDEX).

## 2. Cómo queda en el sistema

Todo está en un solo menú, **KARDEX**, con las mismas pestañas del libro y en el mismo orden.

| Pestaña | Qué se hace |
|---|---|
| N Lev Fis | Crear el conteo físico, capturar kg, ver diferencias y ajustar |
| Catalog CC | Centros de costo y máquinas |
| Cat. Prod | Productos: Id, código contable, código alterno, descripción, unidad |
| Movimientos | Teclear filas como en el Excel, buscar, borrar, exportar |
| ALA · TRE · GAL | La hoja (resumen por producto) y los movimientos de esa hoja |
| CP ZN · DIF SEM · DIF PT · Prod. Mes · CONS | El reporte de esa hoja, calculado solo |
| DES | Desperdicio por producto y planta, y sus movimientos |
| Además: Existencias, Bobinas, Kardex de producto, Control de certificados, Balance, Cierre de mes, Cargar y borrar datos | Lo que el Excel no tenía o tenía en hojas ocultas |

El menú lateral queda en: KARDEX, Pesaje en vivo, Producciones, Historial, Administración y Mi perfil. Inventario, Más reportes KARDEX, Control de inventario y Reportes gerenciales se quitaron del menú (su código se conserva).
