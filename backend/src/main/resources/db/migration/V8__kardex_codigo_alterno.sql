-- ============================================================================
-- V8 · KARDEX · auditoría del catálogo contra «KARDEX Noviembre 3.xlsx»
--   · producto.codigo_alterno: la columna C de Cat. Prod (código sin encabezado,
--     p. ej. 0402-0001), que no se había cargado. 195 productos.
--   · nombres con espacios dobles como en el Excel (Cat. Prod!D), para que la
--     exportación en formato KARDEX salga idéntica. Sólo si nadie los cambió.
-- Sólo añade una columna y completa datos: no borra nada.
-- ============================================================================

ALTER TABLE producto ADD codigo_alterno NVARCHAR(30) NULL;
