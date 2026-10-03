-- =====================================================================
--  El lote que nacio de cada linea de compra
-- ---------------------------------------------------------------------
--  Al confirmar una orden, cada producto crea su propio lote con el costo
--  de esa compra. Para anular hay que saber exactamente cual es: buscarlo
--  por precio falla cuando se compro el mismo producto dos veces al mismo
--  precio, porque son dos lotes distintos.
--
--  Las ordenes anteriores a esta migracion se quedan sin el dato; para
--  esas, la anulacion sigue identificando el lote por costo y fecha.
-- =====================================================================

IF COL_LENGTH('dbo.detalle_orden_compra', 'lote_id') IS NULL
    ALTER TABLE dbo.[detalle_orden_compra] ADD [lote_id] BIGINT NULL;
GO
IF NOT EXISTS (SELECT 1 FROM sys.foreign_keys WHERE name = N'fk_detalle_orden_lote')
    ALTER TABLE dbo.[detalle_orden_compra] WITH CHECK ADD CONSTRAINT [fk_detalle_orden_lote]
        FOREIGN KEY ([lote_id]) REFERENCES dbo.[stock_lote] ([lote_id]);
GO
IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'fk_detalle_orden_lote' AND object_id = OBJECT_ID('dbo.detalle_orden_compra'))
    CREATE INDEX [fk_detalle_orden_lote] ON dbo.[detalle_orden_compra] ([lote_id]);
GO
