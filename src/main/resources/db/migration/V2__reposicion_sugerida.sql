-- =====================================================================
--  Reposicion sugerida de compras
-- ---------------------------------------------------------------------
--  Agrega la politica de stock por producto y almacen (minimo y maximo),
--  los datos del proveedor que hacen falta para sugerir una compra y los
--  campos que identifican una orden nacida de una sugerencia.
--  El sistema nunca crea ordenes solo: propone y el usuario confirma.
-- =====================================================================

-- ---------------------------------------------------------------------
-- Politica de reposicion por producto y almacen
-- Si politica_automatica = 1, el sistema calcula minimo y maximo con el
-- consumo real; si es 0, manda lo que el almacenero escribio a mano.
-- ---------------------------------------------------------------------
ALTER TABLE dbo.[stock] ADD
    [stock_minimo]        DECIMAL(14,3) NULL,
    [stock_maximo]        DECIMAL(14,3) NULL,
    [dias_cobertura]      INT           NULL,
    [politica_automatica] BIT           NOT NULL CONSTRAINT [DF_stock_politica_automatica] DEFAULT 1;
GO

-- ---------------------------------------------------------------------
-- Productos: vida util (para no comprar mas de lo que se vence) y
-- presentacion de compra (caja de 12, saco de 50 kg...)
-- ---------------------------------------------------------------------
ALTER TABLE dbo.[productos] ADD
    [vida_util_dias]  INT           NULL,
    [multiplo_compra] DECIMAL(14,3) NULL;
GO

-- ---------------------------------------------------------------------
-- Proveedores: cuanto demoran y cuanto exigen por pedido
-- ---------------------------------------------------------------------
ALTER TABLE dbo.[proveedores] ADD
    [dias_entrega]        INT           NULL,
    [monto_minimo_pedido] DECIMAL(12,2) NULL;
GO

-- ---------------------------------------------------------------------
-- Ordenes: de donde salio y por que se pidio cada linea
-- ---------------------------------------------------------------------
ALTER TABLE dbo.[ordenes_compra] ADD
    [origen] NVARCHAR(20) NOT NULL CONSTRAINT [DF_ordenes_compra_origen] DEFAULT N'MANUAL',
    CONSTRAINT [CK_ordenes_compra_origen] CHECK ([origen] IN (N'MANUAL', N'SUGERIDA'));
GO

ALTER TABLE dbo.[detalle_orden_compra] ADD [justificacion] NVARCHAR(300) NULL;
GO

-- ---------------------------------------------------------------------
-- Nuevos tipos de aviso
-- ---------------------------------------------------------------------
ALTER TABLE dbo.[notificaciones] DROP CONSTRAINT [CK_notificaciones_tipo];
GO

ALTER TABLE dbo.[notificaciones] ADD CONSTRAINT [CK_notificaciones_tipo] CHECK ([tipo] IN (
    N'STOCK_BAJO', N'LOTE_POR_VENCER', N'PEDIDO_URGENTE', N'STOCK_RECETA_INSUFICIENTE', N'SISTEMA',
    N'REPOSICION_SUGERIDA', N'ORDENES_PENDIENTES', N'GASTO_INUSUAL', N'SALIDAS_INUSUALES'));
GO

-- ---------------------------------------------------------------------
-- Parametros de la sugerencia y de los avisos
-- ---------------------------------------------------------------------
INSERT INTO dbo.[configuracion] ([clave], [valor], [tipo], [grupo], [descripcion], [fecha_creacion]) VALUES
(N'compras.dias_cobertura',        N'7',    N'NUMERO', N'COMPRAS', N'Dias de consumo que debe cubrir una compra sugerida', SYSDATETIME()),
(N'compras.dias_historial',        N'56',   N'NUMERO', N'COMPRAS', N'Dias de historial que se miran para calcular el consumo diario', SYSDATETIME()),
(N'compras.dias_entrega_defecto',  N'2',    N'NUMERO', N'COMPRAS', N'Dias que demora un proveedor cuando no esta registrado', SYSDATETIME()),
(N'compras.factor_seguridad',      N'1.65', N'NUMERO', N'COMPRAS', N'Colchon ante consumo irregular (1.65 cubre el 95% de los casos)', SYSDATETIME()),
(N'alertas.ordenes_pendientes',    N'5',    N'NUMERO', N'ALERTAS', N'Ordenes de compra pendientes a partir de las cuales se avisa', SYSDATETIME()),
(N'alertas.gasto_diario_factor',   N'2',    N'NUMERO', N'ALERTAS', N'Cuantas veces el gasto promedio diario se considera inusual', SYSDATETIME()),
(N'alertas.salidas_dia_factor',    N'2',    N'NUMERO', N'ALERTAS', N'Cuantas veces el promedio de salidas diarias se considera inusual', SYSDATETIME());
GO
