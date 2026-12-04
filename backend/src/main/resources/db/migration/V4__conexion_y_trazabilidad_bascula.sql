CREATE TABLE bascula_conexion (
    id INT PRIMARY KEY,
    configuracion NVARCHAR(3000) NOT NULL
);
ALTER TABLE pesaje ADD lectura_id VARCHAR(36) NULL;
ALTER TABLE pesaje ADD modelo_captura NVARCHAR(170) NULL;
ALTER TABLE pesaje ADD capacidad_captura DECIMAL(10,2) NULL;
ALTER TABLE pesaje ADD division_captura DECIMAL(10,3) NULL;
-- La reserva de lectura es atómica en ServicioSerie; UUID no se vuelve a cargar tras reinicio.
