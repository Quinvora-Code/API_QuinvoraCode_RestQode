-- =====================================================================
--  Proveedor a nivel de producto en la compra
-- ---------------------------------------------------------------------
--  Hasta ahora el proveedor vivia en la cabecera de la orden y en la
--  asignacion del almacen (Auditoria de Stock). Eso no alcanza: en una
--  misma compra se le puede comprar a varios, y el proveedor de hoy no
--  tiene por que ser el de la compra del mes pasado.
--
--  Con esto cada linea de la orden lleva su proveedor, y al confirmar
--  queda congelado en el movimiento historico igual que el precio: si
--  manana cambias el proveedor del producto, la compra vieja no se toca.
--
--  Cada paso comprueba antes si ya existe, para que la migracion corra
--  igual sobre una base nueva o sobre una preparada a mano.
-- =====================================================================

-- ---------------------------------------------------------------------
-- Proveedor elegido para cada producto de la orden
-- ---------------------------------------------------------------------
IF COL_LENGTH('dbo.detalle_orden_compra', 'proveedor_id') IS NULL
    ALTER TABLE dbo.[detalle_orden_compra] ADD [proveedor_id] BIGINT NULL;
GO
IF NOT EXISTS (SELECT 1 FROM sys.foreign_keys WHERE name = N'fk_detalle_orden_proveedor')
    ALTER TABLE dbo.[detalle_orden_compra] WITH CHECK ADD CONSTRAINT [fk_detalle_orden_proveedor]
        FOREIGN KEY ([proveedor_id]) REFERENCES dbo.[proveedores] ([id]);
GO
IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'fk_detalle_orden_proveedor' AND object_id = OBJECT_ID('dbo.detalle_orden_compra'))
    CREATE INDEX [fk_detalle_orden_proveedor] ON dbo.[detalle_orden_compra] ([proveedor_id]);
GO

-- ---------------------------------------------------------------------
-- Proveedor congelado en el movimiento
-- El precio ya queda historico en detalle_orden_compra.precio_unitario,
-- asi que aqui solo hace falta el proveedor.
-- ---------------------------------------------------------------------
IF COL_LENGTH('dbo.movimientos', 'proveedor_id') IS NULL
    ALTER TABLE dbo.[movimientos] ADD [proveedor_id] BIGINT NULL;
GO
IF NOT EXISTS (SELECT 1 FROM sys.foreign_keys WHERE name = N'fk_movimientos_proveedor')
    ALTER TABLE dbo.[movimientos] WITH CHECK ADD CONSTRAINT [fk_movimientos_proveedor]
        FOREIGN KEY ([proveedor_id]) REFERENCES dbo.[proveedores] ([id]);
GO
IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'fk_movimientos_proveedor' AND object_id = OBJECT_ID('dbo.movimientos'))
    CREATE INDEX [fk_movimientos_proveedor] ON dbo.[movimientos] ([proveedor_id]);
GO

-- ---------------------------------------------------------------------
-- Las compras que ya estaban hechas se quedan con el proveedor que
-- tenia la cabecera de su orden, que es el unico dato que existia.
-- ---------------------------------------------------------------------
UPDATE d
SET d.[proveedor_id] = o.[proveedor_id]
FROM dbo.[detalle_orden_compra] d
INNER JOIN dbo.[ordenes_compra] o ON o.[id] = d.[orden_compra_id]
WHERE d.[proveedor_id] IS NULL AND o.[proveedor_id] IS NOT NULL;
GO

UPDATE m
SET m.[proveedor_id] = o.[proveedor_id]
FROM dbo.[movimientos] m
INNER JOIN dbo.[ordenes_compra] o ON o.[id] = m.[orden_compra_id]
WHERE m.[proveedor_id] IS NULL AND o.[proveedor_id] IS NOT NULL;
GO
