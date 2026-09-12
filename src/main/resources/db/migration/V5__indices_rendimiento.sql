-- =====================================================================
--  V5 - Indices para consultas frecuentes
-- ---------------------------------------------------------------------
--  MySQL ya indexa las llaves foraneas. Estos indices cubren los filtros
--  y ordenamientos que usan los listados paginados y los reportes, para
--  que sigan siendo rapidos cuando las tablas crezcan.
-- =====================================================================

-- Historial y reportes filtran por fecha y tipo
CREATE INDEX idx_movimientos_fecha      ON movimientos (fecha);
CREATE INDEX idx_movimientos_tipo_fecha ON movimientos (tipo, fecha);

-- Descuento FIFO: lotes de un producto en un almacen, del mas antiguo al mas nuevo
CREATE INDEX idx_stock_lote_fifo ON stock_lote (producto_id, almacen_id, fecha_ingreso);

-- Trazabilidad del costo por documento
CREATE INDEX idx_consumo_lote_referencia ON consumo_lote (tipo_movimiento, referencia_id);

-- Bandejas de documentos por estado
CREATE INDEX idx_ordenes_estado_fecha ON ordenes_compra (estado, fecha);
CREATE INDEX idx_salidas_estado_fecha ON salidas (estado, fecha);
CREATE INDEX idx_mermas_estado_fecha  ON mermas (estado, fecha);

-- Buscadores
CREATE INDEX idx_productos_nombre   ON productos (nombre);
CREATE INDEX idx_productos_activo   ON productos (activo);
CREATE INDEX idx_proveedores_ruc    ON proveedores (ruc);
CREATE INDEX idx_proveedores_nombre ON proveedores (nombre);
