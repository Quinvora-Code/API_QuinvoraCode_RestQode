-- =====================================================================
--  V3 - Columnas de auditoria en todas las tablas de negocio
-- ---------------------------------------------------------------------
--  Cada registro guarda cuando se creo, cuando cambio por ultima vez y
--  que usuario hizo cada cosa (usuario_creacion_id / usuario_actualizacion_id).
--  Se usan esos nombres porque ordenes_compra ya tiene creado_por como dato
--  de negocio y no deben mezclarse. Las completa automaticamente la clase
--  EntidadAuditable, nadie tiene que acordarse de llenarlas.
-- =====================================================================

-- Tablas que ya tenian fecha_creacion ---------------------------------
ALTER TABLE almacenes   ADD COLUMN fecha_actualizacion DATETIME(6) NULL, ADD COLUMN usuario_creacion_id BIGINT NULL, ADD COLUMN usuario_actualizacion_id BIGINT NULL;
ALTER TABLE locales     ADD COLUMN fecha_actualizacion DATETIME(6) NULL, ADD COLUMN usuario_creacion_id BIGINT NULL, ADD COLUMN usuario_actualizacion_id BIGINT NULL;
ALTER TABLE productos   ADD COLUMN fecha_actualizacion DATETIME(6) NULL, ADD COLUMN usuario_creacion_id BIGINT NULL, ADD COLUMN usuario_actualizacion_id BIGINT NULL;
ALTER TABLE proveedores ADD COLUMN fecha_actualizacion DATETIME(6) NULL, ADD COLUMN usuario_creacion_id BIGINT NULL, ADD COLUMN usuario_actualizacion_id BIGINT NULL;
ALTER TABLE roles       ADD COLUMN fecha_actualizacion DATETIME(6) NULL, ADD COLUMN usuario_creacion_id BIGINT NULL, ADD COLUMN usuario_actualizacion_id BIGINT NULL;
ALTER TABLE usuarios    ADD COLUMN fecha_actualizacion DATETIME(6) NULL, ADD COLUMN usuario_creacion_id BIGINT NULL, ADD COLUMN usuario_actualizacion_id BIGINT NULL;

-- Tablas sin ninguna columna de auditoria -----------------------------
ALTER TABLE areas                ADD COLUMN fecha_creacion DATETIME(6) NULL, ADD COLUMN fecha_actualizacion DATETIME(6) NULL, ADD COLUMN usuario_creacion_id BIGINT NULL, ADD COLUMN usuario_actualizacion_id BIGINT NULL;
ALTER TABLE carta                ADD COLUMN fecha_creacion DATETIME(6) NULL, ADD COLUMN fecha_actualizacion DATETIME(6) NULL, ADD COLUMN usuario_creacion_id BIGINT NULL, ADD COLUMN usuario_actualizacion_id BIGINT NULL;
ALTER TABLE categorias           ADD COLUMN fecha_creacion DATETIME(6) NULL, ADD COLUMN fecha_actualizacion DATETIME(6) NULL, ADD COLUMN usuario_creacion_id BIGINT NULL, ADD COLUMN usuario_actualizacion_id BIGINT NULL;
ALTER TABLE consumo_lote         ADD COLUMN fecha_creacion DATETIME(6) NULL, ADD COLUMN fecha_actualizacion DATETIME(6) NULL, ADD COLUMN usuario_creacion_id BIGINT NULL, ADD COLUMN usuario_actualizacion_id BIGINT NULL;
ALTER TABLE detalle_merma        ADD COLUMN fecha_creacion DATETIME(6) NULL, ADD COLUMN fecha_actualizacion DATETIME(6) NULL, ADD COLUMN usuario_creacion_id BIGINT NULL, ADD COLUMN usuario_actualizacion_id BIGINT NULL;
ALTER TABLE detalle_movimiento   ADD COLUMN fecha_creacion DATETIME(6) NULL, ADD COLUMN fecha_actualizacion DATETIME(6) NULL, ADD COLUMN usuario_creacion_id BIGINT NULL, ADD COLUMN usuario_actualizacion_id BIGINT NULL;
ALTER TABLE detalle_orden_compra ADD COLUMN fecha_creacion DATETIME(6) NULL, ADD COLUMN fecha_actualizacion DATETIME(6) NULL, ADD COLUMN usuario_creacion_id BIGINT NULL, ADD COLUMN usuario_actualizacion_id BIGINT NULL;
ALTER TABLE detalle_salida       ADD COLUMN fecha_creacion DATETIME(6) NULL, ADD COLUMN fecha_actualizacion DATETIME(6) NULL, ADD COLUMN usuario_creacion_id BIGINT NULL, ADD COLUMN usuario_actualizacion_id BIGINT NULL;
ALTER TABLE mermas               ADD COLUMN fecha_creacion DATETIME(6) NULL, ADD COLUMN fecha_actualizacion DATETIME(6) NULL, ADD COLUMN usuario_creacion_id BIGINT NULL, ADD COLUMN usuario_actualizacion_id BIGINT NULL;
ALTER TABLE mesas_restaurante    ADD COLUMN fecha_creacion DATETIME(6) NULL, ADD COLUMN fecha_actualizacion DATETIME(6) NULL, ADD COLUMN usuario_creacion_id BIGINT NULL, ADD COLUMN usuario_actualizacion_id BIGINT NULL;
ALTER TABLE motivos_merma        ADD COLUMN fecha_creacion DATETIME(6) NULL, ADD COLUMN fecha_actualizacion DATETIME(6) NULL, ADD COLUMN usuario_creacion_id BIGINT NULL, ADD COLUMN usuario_actualizacion_id BIGINT NULL;
ALTER TABLE movimientos          ADD COLUMN fecha_creacion DATETIME(6) NULL, ADD COLUMN fecha_actualizacion DATETIME(6) NULL, ADD COLUMN usuario_creacion_id BIGINT NULL, ADD COLUMN usuario_actualizacion_id BIGINT NULL;
ALTER TABLE ordenes_compra       ADD COLUMN fecha_creacion DATETIME(6) NULL, ADD COLUMN fecha_actualizacion DATETIME(6) NULL, ADD COLUMN usuario_creacion_id BIGINT NULL, ADD COLUMN usuario_actualizacion_id BIGINT NULL;
ALTER TABLE permisos             ADD COLUMN fecha_creacion DATETIME(6) NULL, ADD COLUMN fecha_actualizacion DATETIME(6) NULL, ADD COLUMN usuario_creacion_id BIGINT NULL, ADD COLUMN usuario_actualizacion_id BIGINT NULL;
ALTER TABLE salidas              ADD COLUMN fecha_creacion DATETIME(6) NULL, ADD COLUMN fecha_actualizacion DATETIME(6) NULL, ADD COLUMN usuario_creacion_id BIGINT NULL, ADD COLUMN usuario_actualizacion_id BIGINT NULL;
ALTER TABLE stock                ADD COLUMN fecha_creacion DATETIME(6) NULL, ADD COLUMN fecha_actualizacion DATETIME(6) NULL, ADD COLUMN usuario_creacion_id BIGINT NULL, ADD COLUMN usuario_actualizacion_id BIGINT NULL;
ALTER TABLE stock_lote           ADD COLUMN fecha_creacion DATETIME(6) NULL, ADD COLUMN fecha_actualizacion DATETIME(6) NULL, ADD COLUMN usuario_creacion_id BIGINT NULL, ADD COLUMN usuario_actualizacion_id BIGINT NULL;

-- Rellenar la fecha de creacion con la fecha de negocio que ya existia --
UPDATE movimientos    SET fecha_creacion = COALESCE(fecha, NOW(6));
UPDATE ordenes_compra SET fecha_creacion = COALESCE(fecha, NOW(6));
UPDATE salidas        SET fecha_creacion = COALESCE(fecha, NOW(6));
UPDATE mermas         SET fecha_creacion = COALESCE(fecha, NOW(6));
UPDATE consumo_lote   SET fecha_creacion = COALESCE(fecha, NOW(6));
UPDATE stock_lote     SET fecha_creacion = COALESCE(fecha_ingreso, NOW(6));
UPDATE stock          SET fecha_creacion = COALESCE(ultima_actualizacion, NOW(6));

UPDATE areas                SET fecha_creacion = NOW(6) WHERE fecha_creacion IS NULL;
UPDATE carta                SET fecha_creacion = NOW(6) WHERE fecha_creacion IS NULL;
UPDATE categorias           SET fecha_creacion = NOW(6) WHERE fecha_creacion IS NULL;
UPDATE detalle_merma        SET fecha_creacion = NOW(6) WHERE fecha_creacion IS NULL;
UPDATE detalle_movimiento   SET fecha_creacion = NOW(6) WHERE fecha_creacion IS NULL;
UPDATE detalle_orden_compra SET fecha_creacion = NOW(6) WHERE fecha_creacion IS NULL;
UPDATE detalle_salida       SET fecha_creacion = NOW(6) WHERE fecha_creacion IS NULL;
UPDATE mesas_restaurante    SET fecha_creacion = NOW(6) WHERE fecha_creacion IS NULL;
UPDATE motivos_merma        SET fecha_creacion = NOW(6) WHERE fecha_creacion IS NULL;
UPDATE permisos             SET fecha_creacion = NOW(6) WHERE fecha_creacion IS NULL;
UPDATE almacenes            SET fecha_creacion = NOW(6) WHERE fecha_creacion IS NULL;
UPDATE locales              SET fecha_creacion = NOW(6) WHERE fecha_creacion IS NULL;
UPDATE productos            SET fecha_creacion = NOW(6) WHERE fecha_creacion IS NULL;
UPDATE proveedores          SET fecha_creacion = NOW(6) WHERE fecha_creacion IS NULL;
