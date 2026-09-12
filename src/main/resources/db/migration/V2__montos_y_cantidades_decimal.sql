-- =====================================================================
--  V2 - Montos y cantidades en DECIMAL
-- ---------------------------------------------------------------------
--  DOUBLE es binario y redondea mal (0.1 + 0.2 = 0.30000000000000004).
--  Todo lo que es dinero o cantidad pasa a DECIMAL de precision fija:
--    * cantidades ........ DECIMAL(14,3)  admite gramos: 0.250 kg
--    * costos unitarios .. DECIMAL(14,4)  costos por gramo: S/ 0.0454
--    * importes/totales .. DECIMAL(14,2)
--    * precios de carta .. DECIMAL(12,2)
-- =====================================================================

ALTER TABLE productos
    MODIFY precio_actual DECIMAL(14,4) NOT NULL,
    MODIFY stock_minimo  DECIMAL(14,3) NOT NULL;

ALTER TABLE carta
    MODIFY precio DECIMAL(12,2) NOT NULL;

ALTER TABLE stock
    MODIFY cantidad DECIMAL(14,3) NULL;

ALTER TABLE stock_lote
    MODIFY cantidad_inicial    DECIMAL(14,3) NULL,
    MODIFY cantidad_disponible DECIMAL(14,3) NULL,
    MODIFY costo_unitario      DECIMAL(14,4) NULL;

ALTER TABLE consumo_lote
    MODIFY cantidad       DECIMAL(14,3) NULL,
    MODIFY costo_unitario DECIMAL(14,4) NULL;

ALTER TABLE ordenes_compra
    MODIFY monto_total DECIMAL(14,2) NULL;

ALTER TABLE detalle_orden_compra
    MODIFY cantidad        DECIMAL(14,3) NULL,
    MODIFY precio_unitario DECIMAL(14,4) NULL,
    MODIFY importe_total   DECIMAL(14,2) NULL;

ALTER TABLE detalle_salida
    MODIFY cantidad_pedido   DECIMAL(14,3) NULL,
    MODIFY cantidad_despacho DECIMAL(14,3) NULL,
    MODIFY precio_unitario   DECIMAL(14,4) NULL;

ALTER TABLE detalle_merma
    MODIFY cantidad        DECIMAL(14,3) NULL,
    MODIFY precio_unitario DECIMAL(14,4) NULL;

ALTER TABLE movimientos
    MODIFY cantidad DECIMAL(14,3) NULL;

ALTER TABLE detalle_movimiento
    MODIFY cantidad              DECIMAL(14,3) NOT NULL,
    MODIFY stock_antes_origen    DECIMAL(14,3) NULL,
    MODIFY stock_despues_origen  DECIMAL(14,3) NULL,
    MODIFY stock_antes_destino   DECIMAL(14,3) NULL,
    MODIFY stock_despues_destino DECIMAL(14,3) NULL;
