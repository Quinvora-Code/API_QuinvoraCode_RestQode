-- =====================================================================
--  El costo con el que se valoriza cada movimiento
-- ---------------------------------------------------------------------
--  Los reportes valorizaban todo con el precio actual del producto, no
--  con el que tenia cuando ocurrio el movimiento. Se nota al anular una
--  compra: el ajuste sacaba mercaderia comprada a 6.50 pero la mostraba
--  a 7.85, que es el precio al que volvio el producto.
--
--  Guardando el costo en el propio movimiento, el historial deja de
--  moverse cada vez que cambia el precio de lista.
-- =====================================================================

IF COL_LENGTH('dbo.movimientos', 'precio_unitario') IS NULL
    ALTER TABLE dbo.[movimientos] ADD [precio_unitario] DECIMAL(14,4) NULL;
GO

-- Los movimientos que ya existen toman el precio de su documento, que es
-- el unico dato historico disponible; si no lo tienen, se quedan en NULL
-- y siguen valorizandose con el precio de lista como hasta ahora.
UPDATE m
SET m.[precio_unitario] = d.[precio_unitario]
FROM dbo.[movimientos] m
INNER JOIN dbo.[detalle_orden_compra] d
        ON d.[orden_compra_id] = m.[orden_compra_id] AND d.[producto_id] = m.[producto_id]
WHERE m.[precio_unitario] IS NULL AND m.[orden_compra_id] IS NOT NULL;
GO

UPDATE m
SET m.[precio_unitario] = d.[precio_unitario]
FROM dbo.[movimientos] m
INNER JOIN dbo.[detalle_salida] d
        ON d.[salida_id] = m.[salida_id] AND d.[producto_id] = m.[producto_id]
WHERE m.[precio_unitario] IS NULL AND m.[salida_id] IS NOT NULL;
GO

UPDATE m
SET m.[precio_unitario] = d.[precio_unitario]
FROM dbo.[movimientos] m
INNER JOIN dbo.[detalle_merma] d
        ON d.[merma_id] = m.[merma_id] AND d.[producto_id] = m.[producto_id]
WHERE m.[precio_unitario] IS NULL AND m.[merma_id] IS NOT NULL;
GO

-- Los ajustes nacidos de una anulacion toman el costo del documento anulado
UPDATE m
SET m.[precio_unitario] = d.[precio_unitario]
FROM dbo.[movimientos] m
INNER JOIN dbo.[detalle_orden_compra] d
        ON d.[orden_compra_id] = m.[referencia_id] AND d.[producto_id] = m.[producto_id]
WHERE m.[precio_unitario] IS NULL AND m.[referencia_tipo] = N'ANULACION_ORDEN_COMPRA';
GO

UPDATE m
SET m.[precio_unitario] = d.[precio_unitario]
FROM dbo.[movimientos] m
INNER JOIN dbo.[detalle_salida] d
        ON d.[salida_id] = m.[referencia_id] AND d.[producto_id] = m.[producto_id]
WHERE m.[precio_unitario] IS NULL AND m.[referencia_tipo] = N'ANULACION_SALIDA';
GO

UPDATE m
SET m.[precio_unitario] = d.[precio_unitario]
FROM dbo.[movimientos] m
INNER JOIN dbo.[detalle_merma] d
        ON d.[merma_id] = m.[referencia_id] AND d.[producto_id] = m.[producto_id]
WHERE m.[precio_unitario] IS NULL AND m.[referencia_tipo] = N'ANULACION_MERMA';
GO
