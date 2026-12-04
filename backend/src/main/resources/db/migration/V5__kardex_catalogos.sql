-- ============================================================================
--  V5 · KARDEX · catálogo contable
--
--  Amplía las tablas existentes en lugar de duplicarlas:
--    · area     → también es el CENTRO DE COSTO del KARDEX (abreviatura,
--                 código contable y clase: planta, bodega, origen, consumo…).
--    · producto → también es el PRODUCTO DEL KARDEX (Id KARDEX, código
--                 contable, familia, tipo, calibre, SAE, unidad de
--                 presentación y kg por unidad).
--    · unidad_medida → factor de conversión a kg (qq = 45.36 kg).
--  Tablas nuevas: tipo_producto, producto_alias (Id «SEM…»), maquina.
--
--  Sólo añade columnas NULL y tablas: no borra ni altera datos existentes.
--  La unicidad de abreviatura e Id KARDEX la exige el servicio (no se usan
--  índices filtrados para que las pruebas en H2 apliquen el mismo esquema).
-- ============================================================================

-- ---- Centros de costo (sobre area) -----------------------------------------
ALTER TABLE area ADD abreviatura NVARCHAR(8) NULL;
ALTER TABLE area ADD codigo_contable NVARCHAR(8) NULL;
-- SQL Server compila el script completo como un solo lote: una restricción
-- que nombra una columna recién añadida debe ir en la misma sentencia ADD.
ALTER TABLE area ADD clase NVARCHAR(10) NULL
    CONSTRAINT ck_area_clase
    CHECK (clase IS NULL OR clase IN ('PLANTA', 'BODEGA', 'ORIGEN', 'CONSUMO', 'DESTINO'));
-- Planta física donde se procesa una familia que el KARDEX codifica aparte
-- (ALR alambre recocido → REC; ALG alambre galvanizado → ROL). Sólo agrupa
-- las diferencias por planta: no cambia ningún saldo.
ALTER TABLE area ADD planta_id BIGINT NULL
    CONSTRAINT fk_area_planta REFERENCES area (id);
CREATE INDEX ix_area_abreviatura ON area (abreviatura);

-- ---- Tipos de producto (código TT de CC-TT-NNNN) ---------------------------
CREATE TABLE tipo_producto (
    codigo  CHAR(2)       NOT NULL,
    nombre  NVARCHAR(60)  NOT NULL,
    CONSTRAINT pk_tipo_producto PRIMARY KEY (codigo)
);

-- ---- Unidades: factor a kg -------------------------------------------------
ALTER TABLE unidad_medida ADD factor_kg DECIMAL(12,5) NULL;

-- ---- Productos del KARDEX (sobre producto) ---------------------------------
-- El nombre crece a 160: las descripciones del KARDEX llegan a 72 caracteres
-- y, cuando se repiten, se les añade el código contable.
ALTER TABLE producto DROP CONSTRAINT uq_producto_nombre;
ALTER TABLE producto ALTER COLUMN nombre NVARCHAR(160) NOT NULL;
ALTER TABLE producto ADD CONSTRAINT uq_producto_nombre UNIQUE (nombre);

ALTER TABLE producto ADD id_kardex NVARCHAR(24) NULL;
ALTER TABLE producto ADD codigo_contable NVARCHAR(16) NULL;
ALTER TABLE producto ADD area_id BIGINT NULL
    CONSTRAINT fk_producto_area REFERENCES area (id);
ALTER TABLE producto ADD tipo_producto CHAR(2) NULL
    CONSTRAINT fk_producto_tipo REFERENCES tipo_producto (codigo);
ALTER TABLE producto ADD calibre NVARCHAR(16) NULL;
ALTER TABLE producto ADD sae NVARCHAR(12) NULL;
ALTER TABLE producto ADD unidad_id BIGINT NULL
    CONSTRAINT fk_producto_unidad REFERENCES unidad_medida (id);
ALTER TABLE producto ADD kg_por_unidad DECIMAL(12,4) NULL
    CONSTRAINT ck_producto_kg_unidad CHECK (kg_por_unidad IS NULL OR kg_por_unidad > 0);
ALTER TABLE producto ADD numero_kardex INT NULL;
CREATE INDEX ix_producto_id_kardex ON producto (id_kardex);
CREATE INDEX ix_producto_codigo    ON producto (codigo_contable);

-- ---- Alias «SEM…» -----------------------------------------------------------
-- En el KARDEX, «SEMTRE14» es TRE14 saliendo de la bodega SEM: mismo código
-- contable, otro origen. El alias guarda esa equivalencia para importar.
CREATE TABLE producto_alias (
    alias        NVARCHAR(24) NOT NULL,
    producto_id  BIGINT       NOT NULL,
    area_id      BIGINT       NULL,          -- bodega de origen implícita (SEM)
    CONSTRAINT pk_producto_alias          PRIMARY KEY (alias),
    CONSTRAINT fk_producto_alias_producto FOREIGN KEY (producto_id) REFERENCES producto (id),
    CONSTRAINT fk_producto_alias_area     FOREIGN KEY (area_id)     REFERENCES area (id)
);

-- ---- Máquinas ---------------------------------------------------------------
CREATE TABLE maquina (
    id           BIGINT        IDENTITY(1,1) NOT NULL,
    codigo       NVARCHAR(10)  NOT NULL,
    area_id      BIGINT        NOT NULL,
    descripcion  NVARCHAR(120) NULL,
    activa       BIT           NOT NULL,
    CONSTRAINT pk_maquina         PRIMARY KEY (id),
    CONSTRAINT uq_maquina_codigo  UNIQUE (area_id, codigo),
    CONSTRAINT fk_maquina_area    FOREIGN KEY (area_id) REFERENCES area (id)
);
