-- ============================================================================
--  V7 · KARDEX · certificados, movimientos, periodos, inventario físico y
--  consumo contable.
--
--  · certificado  número que INCASA asigna a cada bobina. Se REGISTRA (no lo
--                 genera el sistema) y acompaña a la bobina en todos sus
--                 movimientos. Su ubicación y estado se recalculan a partir
--                 de los movimientos vigentes.
--  · movimiento   libro mayor del KARDEX. Tipos:
--                   I   saldo inicial          E   entrada de producción
--                   S   salida de bodega        D   devolución de planta
--                   T   producto terminado      DES desperdicio
--                   TR  traslado entre centros  AJ  ajuste por inventario físico
--                 Existencia de una bodega = Σ peso con destino = bodega
--                                           − Σ peso con origen  = bodega.
--  · periodo / saldo_periodo   cierre mensual y foto del inventario final.
--  · conteo_fisico(+_detalle)  inventario físico contra KARDEX.
--  · consumo_contable          consumo ya aplicado en el sistema contable
--                              (columna «SISTEMA» de la hoja CONS).
--  · importacion               cada archivo de Movimientos importado (huella
--                              SHA-256 para no cargar dos veces el mismo).
--
--  Nada se borra: movimientos y certificados se ANULAN con quién, cuándo y por qué.
-- ============================================================================

CREATE TABLE importacion (
    id            BIGINT         IDENTITY(1,1) NOT NULL,
    archivo       NVARCHAR(200)  NOT NULL,
    huella        CHAR(64)       NOT NULL,
    filas         INT            NOT NULL,
    movimientos   INT            NOT NULL,
    creado_por_id BIGINT         NOT NULL,
    creado_por    NVARCHAR(170)  NOT NULL,
    creado_en     DATETIMEOFFSET(3) NOT NULL,
    observaciones NVARCHAR(500)  NULL,
    CONSTRAINT pk_importacion        PRIMARY KEY (id),
    CONSTRAINT uq_importacion_huella UNIQUE (huella),
    CONSTRAINT fk_importacion_usuario FOREIGN KEY (creado_por_id) REFERENCES usuario (id)
);

CREATE TABLE certificado (
    id               BIGINT         IDENTITY(1,1) NOT NULL,
    numero           NVARCHAR(20)   NOT NULL,
    producto_id      BIGINT         NOT NULL,
    peso_kg          DECIMAL(12,2)  NOT NULL,
    fecha            DATE           NOT NULL,
    area_emisora_id  BIGINT         NULL,           -- planta que produjo la bobina
    pesaje_id        BIGINT         NULL,           -- pesaje del sistema que lo respalda
    registro         NVARCHAR(12)   NOT NULL,
    estado           NVARCHAR(12)   NOT NULL,
    area_actual_id   BIGINT         NULL,           -- dónde está ahora (bodega o planta)
    observaciones    NVARCHAR(500)  NULL,
    creado_por       NVARCHAR(170)  NOT NULL,
    creado_en        DATETIMEOFFSET(3) NOT NULL,
    modificado_en    DATETIMEOFFSET(3) NULL,
    modificado_por   NVARCHAR(40)   NULL,
    anulado_en       DATETIMEOFFSET(3) NULL,
    anulado_por      NVARCHAR(40)   NULL,
    motivo_anulacion NVARCHAR(300)  NULL,
    CONSTRAINT pk_certificado          PRIMARY KEY (id),
    CONSTRAINT uq_certificado_numero   UNIQUE (numero),
    CONSTRAINT fk_certificado_producto FOREIGN KEY (producto_id)     REFERENCES producto (id),
    CONSTRAINT fk_certificado_emisora  FOREIGN KEY (area_emisora_id) REFERENCES area (id),
    CONSTRAINT fk_certificado_actual   FOREIGN KEY (area_actual_id)  REFERENCES area (id),
    CONSTRAINT fk_certificado_pesaje   FOREIGN KEY (pesaje_id)       REFERENCES pesaje (id),
    CONSTRAINT ck_certificado_peso     CHECK (peso_kg > 0),
    CONSTRAINT ck_certificado_registro CHECK (registro IN ('MANUAL', 'IMPORTACION')),
    CONSTRAINT ck_certificado_estado   CHECK (estado IN ('EN_BODEGA', 'EN_PLANTA', 'DESPACHADO', 'SIN_UBICAR', 'ANULADO'))
);
CREATE INDEX ix_certificado_estado   ON certificado (estado, area_actual_id);
CREATE INDEX ix_certificado_producto ON certificado (producto_id);

CREATE TABLE movimiento (
    id               BIGINT         IDENTITY(1,1) NOT NULL,
    tipo             NVARCHAR(3)    NOT NULL,
    fecha            DATE           NOT NULL,
    producto_id      BIGINT         NOT NULL,
    origen_id        BIGINT         NULL,
    destino_id       BIGINT         NULL,
    peso_kg          DECIMAL(12,2)  NOT NULL,
    cantidad         DECIMAL(14,2)  NULL,
    unidad_id        BIGINT         NULL,
    certificado_id   BIGINT         NULL,
    pesaje_id        BIGINT         NULL,
    produccion_id    BIGINT         NULL,
    maquina_id       BIGINT         NULL,
    turno            CHAR(1)        NULL,
    documento        NVARCHAR(40)   NULL,
    observaciones    NVARCHAR(500)  NULL,
    registro         NVARCHAR(12)   NOT NULL,
    importacion_id   BIGINT         NULL,
    fila_origen      INT            NULL,
    creado_por_id    BIGINT         NOT NULL,
    creado_por       NVARCHAR(170)  NOT NULL,
    creado_en        DATETIMEOFFSET(3) NOT NULL,
    modificado_en    DATETIMEOFFSET(3) NULL,
    modificado_por   NVARCHAR(40)   NULL,
    anulado_en       DATETIMEOFFSET(3) NULL,
    anulado_por      NVARCHAR(40)   NULL,
    motivo_anulacion NVARCHAR(300)  NULL,
    CONSTRAINT pk_movimiento             PRIMARY KEY (id),
    CONSTRAINT fk_movimiento_producto    FOREIGN KEY (producto_id)    REFERENCES producto (id),
    CONSTRAINT fk_movimiento_origen      FOREIGN KEY (origen_id)      REFERENCES area (id),
    CONSTRAINT fk_movimiento_destino     FOREIGN KEY (destino_id)     REFERENCES area (id),
    CONSTRAINT fk_movimiento_unidad      FOREIGN KEY (unidad_id)      REFERENCES unidad_medida (id),
    CONSTRAINT fk_movimiento_certificado FOREIGN KEY (certificado_id) REFERENCES certificado (id),
    CONSTRAINT fk_movimiento_pesaje      FOREIGN KEY (pesaje_id)      REFERENCES pesaje (id),
    CONSTRAINT fk_movimiento_produccion  FOREIGN KEY (produccion_id)  REFERENCES produccion (id),
    CONSTRAINT fk_movimiento_maquina     FOREIGN KEY (maquina_id)     REFERENCES maquina (id),
    CONSTRAINT fk_movimiento_importacion FOREIGN KEY (importacion_id) REFERENCES importacion (id),
    CONSTRAINT fk_movimiento_usuario     FOREIGN KEY (creado_por_id)  REFERENCES usuario (id),
    CONSTRAINT ck_movimiento_tipo        CHECK (tipo IN ('I', 'E', 'S', 'D', 'T', 'DES', 'TR', 'AJ')),
    CONSTRAINT ck_movimiento_peso        CHECK (peso_kg > 0),
    CONSTRAINT ck_movimiento_cantidad    CHECK (cantidad IS NULL OR cantidad > 0),
    CONSTRAINT ck_movimiento_turno       CHECK (turno IS NULL OR turno IN ('A', 'B', 'C')),
    CONSTRAINT ck_movimiento_registro    CHECK (registro IN ('MANUAL', 'IMPORTACION', 'AJUSTE')),
    CONSTRAINT ck_movimiento_lugares     CHECK (origen_id IS NOT NULL OR destino_id IS NOT NULL)
);
CREATE INDEX ix_movimiento_fecha       ON movimiento (fecha);
CREATE INDEX ix_movimiento_producto    ON movimiento (producto_id, fecha);
CREATE INDEX ix_movimiento_certificado ON movimiento (certificado_id);
CREATE INDEX ix_movimiento_destino     ON movimiento (destino_id, tipo, fecha);
CREATE INDEX ix_movimiento_origen      ON movimiento (origen_id, tipo, fecha);
CREATE INDEX ix_movimiento_pesaje      ON movimiento (pesaje_id);

CREATE TABLE periodo (
    id            BIGINT         IDENTITY(1,1) NOT NULL,
    anio          INT            NOT NULL,
    mes           INT            NOT NULL,
    estado        NVARCHAR(10)   NOT NULL,
    cerrado_por   NVARCHAR(40)   NULL,
    cerrado_en    DATETIMEOFFSET(3) NULL,
    observaciones NVARCHAR(500)  NULL,
    CONSTRAINT pk_periodo        PRIMARY KEY (id),
    CONSTRAINT uq_periodo_mes    UNIQUE (anio, mes),
    CONSTRAINT ck_periodo_mes    CHECK (mes BETWEEN 1 AND 12),
    CONSTRAINT ck_periodo_estado CHECK (estado IN ('ABIERTO', 'CERRADO'))
);

CREATE TABLE saldo_periodo (
    periodo_id    BIGINT         NOT NULL,
    producto_id   BIGINT         NOT NULL,
    area_id       BIGINT         NOT NULL,
    kg            DECIMAL(14,2)  NOT NULL,
    certificados  INT            NOT NULL,
    CONSTRAINT pk_saldo_periodo          PRIMARY KEY (periodo_id, producto_id, area_id),
    CONSTRAINT fk_saldo_periodo_periodo  FOREIGN KEY (periodo_id)  REFERENCES periodo (id),
    CONSTRAINT fk_saldo_periodo_producto FOREIGN KEY (producto_id) REFERENCES producto (id),
    CONSTRAINT fk_saldo_periodo_area     FOREIGN KEY (area_id)     REFERENCES area (id)
);

CREATE TABLE conteo_fisico (
    id            BIGINT         IDENTITY(1,1) NOT NULL,
    fecha_corte   DATE           NOT NULL,
    area_id       BIGINT         NOT NULL,
    estado        NVARCHAR(10)   NOT NULL,
    observaciones NVARCHAR(500)  NULL,
    creado_por    NVARCHAR(170)  NOT NULL,
    creado_en     DATETIMEOFFSET(3) NOT NULL,
    cerrado_por   NVARCHAR(40)   NULL,
    cerrado_en    DATETIMEOFFSET(3) NULL,
    CONSTRAINT pk_conteo_fisico        PRIMARY KEY (id),
    CONSTRAINT fk_conteo_fisico_area   FOREIGN KEY (area_id) REFERENCES area (id),
    CONSTRAINT ck_conteo_fisico_estado CHECK (estado IN ('BORRADOR', 'CERRADO', 'AJUSTADO', 'ANULADO'))
);

CREATE TABLE conteo_fisico_detalle (
    id            BIGINT         IDENTITY(1,1) NOT NULL,
    conteo_id     BIGINT         NOT NULL,
    producto_id   BIGINT         NOT NULL,
    kg_fisico     DECIMAL(14,2)  NOT NULL,
    kg_kardex     DECIMAL(14,2)  NULL,
    observaciones NVARCHAR(300)  NULL,
    CONSTRAINT pk_conteo_fisico_detalle PRIMARY KEY (id),
    CONSTRAINT uq_conteo_fisico_detalle UNIQUE (conteo_id, producto_id),
    CONSTRAINT fk_conteo_detalle_conteo   FOREIGN KEY (conteo_id)   REFERENCES conteo_fisico (id),
    CONSTRAINT fk_conteo_detalle_producto FOREIGN KEY (producto_id) REFERENCES producto (id),
    CONSTRAINT ck_conteo_detalle_kg       CHECK (kg_fisico >= 0)
);

CREATE TABLE consumo_contable (
    id             BIGINT         IDENTITY(1,1) NOT NULL,
    anio           INT            NOT NULL,
    mes            INT            NOT NULL,
    area_id        BIGINT         NOT NULL,
    producto_id    BIGINT         NOT NULL,
    kg_aplicado    DECIMAL(14,2)  NOT NULL,
    documento      NVARCHAR(40)   NULL,
    observaciones  NVARCHAR(300)  NULL,
    registrado_por NVARCHAR(40)   NOT NULL,
    registrado_en  DATETIMEOFFSET(3) NOT NULL,
    CONSTRAINT pk_consumo_contable          PRIMARY KEY (id),
    CONSTRAINT uq_consumo_contable          UNIQUE (anio, mes, area_id, producto_id),
    CONSTRAINT fk_consumo_contable_area     FOREIGN KEY (area_id)     REFERENCES area (id),
    CONSTRAINT fk_consumo_contable_producto FOREIGN KEY (producto_id) REFERENCES producto (id),
    CONSTRAINT ck_consumo_contable_mes      CHECK (mes BETWEEN 1 AND 12),
    CONSTRAINT ck_consumo_contable_kg       CHECK (kg_aplicado >= 0)
);

-- ---- Permisos del KARDEX -----------------------------------------------------
INSERT INTO permiso (codigo, nombre, descripcion, fijo, orden) VALUES
    ('REGISTRAR_MOVIMIENTOS', N'Registrar movimientos',
        N'Registrar entradas, salidas, devoluciones, traslados, desperdicios, terminados y certificados del KARDEX', 0, 11),
    ('GESTIONAR_INVENTARIO',  N'Gestionar inventario',
        N'Cerrar periodos, inventarios físicos y ajustes, consumo contable e importación del KARDEX', 0, 12);

INSERT INTO rol_permiso (rol, permiso) VALUES
    ('ADMINISTRADOR', 'REGISTRAR_MOVIMIENTOS'),
    ('ADMINISTRADOR', 'GESTIONAR_INVENTARIO'),
    ('SUPERVISOR',    'REGISTRAR_MOVIMIENTOS'),
    ('SUPERVISOR',    'GESTIONAR_INVENTARIO');
