-- =====================================================================
--  V4 - Estados y tipos con valores cerrados (ENUM)
-- ---------------------------------------------------------------------
--  Antes eran VARCHAR libres: un "Salida" en lugar de "SALIDA" rompia los
--  reportes sin avisar. Ahora la base solo acepta los valores validos.
--
--  Tambien se agregan referencia_tipo / referencia_id a movimientos: una
--  referencia generica SIN llave foranea. Permite que otros modulos (por
--  ejemplo el restaurante al descontar recetas) registren movimientos sin
--  que el modulo de almacen dependa de sus tablas.
-- =====================================================================

-- Normalizar valores existentes antes de restringirlos ----------------
UPDATE movimientos          SET tipo = UPPER(TRIM(tipo));
UPDATE consumo_lote         SET tipo_movimiento = UPPER(TRIM(tipo_movimiento));
UPDATE salidas              SET estado = UPPER(TRIM(COALESCE(estado, 'PENDIENTE'))),
                                tipo_destino = UPPER(TRIM(tipo_destino));
UPDATE mermas               SET estado = UPPER(TRIM(COALESCE(estado, 'PENDIENTE')));
UPDATE ordenes_compra       SET estado = UPPER(TRIM(COALESCE(estado, 'PENDIENTE'))),
                                metodo_pago = UPPER(TRIM(metodo_pago));
UPDATE detalle_orden_compra SET metodo_pago = UPPER(TRIM(metodo_pago));

-- Movimientos de inventario -------------------------------------------
ALTER TABLE movimientos
    MODIFY tipo ENUM('INGRESO','SALIDA','TRASPASO','MERMA','CONSUMO','AJUSTE') NOT NULL,
    ADD COLUMN referencia_tipo VARCHAR(30) NULL AFTER tipo,
    ADD COLUMN referencia_id BIGINT NULL AFTER referencia_tipo,
    ADD INDEX idx_movimientos_referencia (referencia_tipo, referencia_id);

ALTER TABLE consumo_lote
    MODIFY tipo_movimiento ENUM('INGRESO','SALIDA','TRASPASO','MERMA','CONSUMO','AJUSTE') NOT NULL;

-- Documentos de almacen ------------------------------------------------
ALTER TABLE ordenes_compra
    MODIFY estado      ENUM('PENDIENTE','CONFIRMADA','ANULADA') NOT NULL DEFAULT 'PENDIENTE',
    MODIFY metodo_pago ENUM('EFECTIVO','TARJETA','TRANSFERENCIA','YAPE','PLIN','CREDITO') NULL;

ALTER TABLE detalle_orden_compra
    MODIFY metodo_pago ENUM('EFECTIVO','TARJETA','TRANSFERENCIA','YAPE','PLIN','CREDITO') NULL;

ALTER TABLE salidas
    MODIFY estado       ENUM('PENDIENTE','CONFIRMADA','ANULADA') NOT NULL DEFAULT 'PENDIENTE',
    MODIFY tipo_destino ENUM('LOCAL','ALMACEN') NULL;

ALTER TABLE mermas
    MODIFY estado ENUM('PENDIENTE','CONFIRMADA','ANULADA') NOT NULL DEFAULT 'PENDIENTE';
