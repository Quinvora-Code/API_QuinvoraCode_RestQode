-- =====================================================================
--  Sistema Loloyta - Esquema inicial (SQL Server)
-- ---------------------------------------------------------------------
--  Migracion V1 de Flyway: crea la estructura completa sobre una base vacia.
--  Si la base ya tiene las tablas (importadas desde el backup), Flyway la
--  marca como version 1 (baseline) y no ejecuta este archivo.
--
--  Convenciones:
--   - Textos en NVARCHAR (Unicode). Estados como NVARCHAR + CHECK.
--   - UNIQUE sobre columnas que aceptan NULL = indice unico filtrado
--     (WHERE columna IS NOT NULL), para permitir varios NULL.
--   - La base debe crearse con collation Modern_Spanish_100_CI_AI
--     (no distingue mayusculas ni tildes en busquedas).
--  48 tablas.
-- =====================================================================

-- ---------------------------------------------------------------------
--  TABLAS
-- ---------------------------------------------------------------------

CREATE TABLE dbo.[almacenes] (
    [id] BIGINT IDENTITY(1, 1) NOT NULL,
    [activo] BIT NULL,
    [fecha_creacion] DATETIME2(6) NULL,
    [nombre] NVARCHAR(255) NULL,
    [ubicacion] NVARCHAR(255) NULL,
    [fecha_actualizacion] DATETIME2(6) NULL,
    [usuario_creacion_id] BIGINT NULL,
    [usuario_actualizacion_id] BIGINT NULL,
    [sede_id] BIGINT NULL,
    CONSTRAINT [PK_almacenes] PRIMARY KEY ([id])
);

CREATE TABLE dbo.[areas] (
    [id] BIGINT IDENTITY(1, 1) NOT NULL,
    [nombre] NVARCHAR(255) NULL,
    [local_id] BIGINT NULL,
    [fecha_creacion] DATETIME2(6) NULL,
    [fecha_actualizacion] DATETIME2(6) NULL,
    [usuario_creacion_id] BIGINT NULL,
    [usuario_actualizacion_id] BIGINT NULL,
    CONSTRAINT [PK_areas] PRIMARY KEY ([id])
);

CREATE TABLE dbo.[auditoria_log] (
    [id] BIGINT IDENTITY(1, 1) NOT NULL,
    [tabla] NVARCHAR(60) NOT NULL,
    [entidad] NVARCHAR(60) NOT NULL,
    [registro_id] NVARCHAR(40) NULL,
    [accion] NVARCHAR(10) NOT NULL,
    [usuario_id] BIGINT NULL,
    [campos_modificados] NVARCHAR(500) NULL,
    [datos_anteriores] NVARCHAR(MAX) NULL,
    [datos_nuevos] NVARCHAR(MAX) NULL,
    [ip] NVARCHAR(45) NULL,
    [fecha] DATETIME2(6) NOT NULL,
    CONSTRAINT [PK_auditoria_log] PRIMARY KEY ([id]),
    CONSTRAINT [CK_auditoria_log_accion] CHECK ([accion] IN (N'CREAR', N'ACTUALIZAR', N'ELIMINAR'))
);

CREATE TABLE dbo.[caja_movimientos] (
    [id] BIGINT IDENTITY(1, 1) NOT NULL,
    [caja_turno_id] BIGINT NOT NULL,
    [tipo] NVARCHAR(7) NOT NULL,
    [concepto] NVARCHAR(150) NOT NULL,
    [monto] DECIMAL(12,2) NOT NULL,
    [usuario_id] BIGINT NULL,
    [fecha] DATETIME2(6) NOT NULL,
    [fecha_creacion] DATETIME2(6) NULL,
    [fecha_actualizacion] DATETIME2(6) NULL,
    [usuario_creacion_id] BIGINT NULL,
    [usuario_actualizacion_id] BIGINT NULL,
    CONSTRAINT [PK_caja_movimientos] PRIMARY KEY ([id]),
    CONSTRAINT [CK_caja_movimientos_tipo] CHECK ([tipo] IN (N'INGRESO', N'EGRESO'))
);

CREATE TABLE dbo.[caja_turnos] (
    [id] BIGINT IDENTITY(1, 1) NOT NULL,
    [sede_id] BIGINT NOT NULL,
    [usuario_apertura_id] BIGINT NOT NULL,
    [usuario_cierre_id] BIGINT NULL,
    [fecha_apertura] DATETIME2(6) NOT NULL,
    [fecha_cierre] DATETIME2(6) NULL,
    [monto_inicial] DECIMAL(12,2) NOT NULL CONSTRAINT [DF_caja_turnos_monto_inicial] DEFAULT 0.00,
    [efectivo_esperado] DECIMAL(12,2) NULL,  -- Calculado al cerrar: inicial + cobros en efectivo + ingresos - egresos
    [monto_contado] DECIMAL(12,2) NULL,  -- Lo que el cajero conto fisicamente
    [diferencia] DECIMAL(12,2) NULL,  -- contado - esperado
    [estado] NVARCHAR(7) NOT NULL CONSTRAINT [DF_caja_turnos_estado] DEFAULT N'ABIERTA',
    [observacion] NVARCHAR(250) NULL,
    [fecha_creacion] DATETIME2(6) NULL,
    [fecha_actualizacion] DATETIME2(6) NULL,
    [usuario_creacion_id] BIGINT NULL,
    [usuario_actualizacion_id] BIGINT NULL,
    CONSTRAINT [PK_caja_turnos] PRIMARY KEY ([id]),
    CONSTRAINT [CK_caja_turnos_estado] CHECK ([estado] IN (N'ABIERTA', N'CERRADA'))
);

CREATE TABLE dbo.[carta] (
    [carta_id] BIGINT IDENTITY(1, 1) NOT NULL,
    [disponible] BIT NOT NULL,
    [nombre] NVARCHAR(255) NULL,
    [precio] DECIMAL(12,2) NOT NULL,
    [tipo] NVARCHAR(8) NULL,
    [fecha_creacion] DATETIME2(6) NULL,
    [fecha_actualizacion] DATETIME2(6) NULL,
    [usuario_creacion_id] BIGINT NULL,
    [usuario_actualizacion_id] BIGINT NULL,
    CONSTRAINT [PK_carta] PRIMARY KEY ([carta_id]),
    CONSTRAINT [CK_carta_tipo] CHECK ([tipo] IN (N'BEBIDA', N'PLATILLO', N'POSTRE'))
);

CREATE TABLE dbo.[categorias] (
    [id] BIGINT IDENTITY(1, 1) NOT NULL,
    [activo] BIT NULL,
    [descripcion] NVARCHAR(255) NULL,
    [nombre] NVARCHAR(255) NULL,
    [fecha_creacion] DATETIME2(6) NULL,
    [fecha_actualizacion] DATETIME2(6) NULL,
    [usuario_creacion_id] BIGINT NULL,
    [usuario_actualizacion_id] BIGINT NULL,
    CONSTRAINT [PK_categorias] PRIMARY KEY ([id])
);

CREATE TABLE dbo.[clientes] (
    [id] BIGINT IDENTITY(1, 1) NOT NULL,
    [tipo_documento] NVARCHAR(13) NOT NULL CONSTRAINT [DF_clientes_tipo_documento] DEFAULT N'SIN_DOCUMENTO',
    [numero_documento] NVARCHAR(15) NULL,
    [nombre] NVARCHAR(150) NOT NULL,
    [direccion] NVARCHAR(200) NULL,
    [telefono] NVARCHAR(30) NULL,
    [correo] NVARCHAR(120) NULL,
    [activo] BIT NOT NULL CONSTRAINT [DF_clientes_activo] DEFAULT 1,
    [fecha_creacion] DATETIME2(6) NULL,
    [fecha_actualizacion] DATETIME2(6) NULL,
    [usuario_creacion_id] BIGINT NULL,
    [usuario_actualizacion_id] BIGINT NULL,
    CONSTRAINT [PK_clientes] PRIMARY KEY ([id]),
    CONSTRAINT [CK_clientes_tipo_documento] CHECK ([tipo_documento] IN (N'SIN_DOCUMENTO', N'DNI', N'RUC', N'CE', N'PASAPORTE'))
);

CREATE TABLE dbo.[comprobantes] (
    [id] BIGINT IDENTITY(1, 1) NOT NULL,
    [pedido_id] BIGINT NOT NULL,
    [serie_id] BIGINT NOT NULL,
    [tipo] NVARCHAR(7) NOT NULL,
    [serie] NVARCHAR(4) NOT NULL,
    [correlativo] INT NOT NULL,
    [numero] NVARCHAR(20) NOT NULL,  -- Serie-correlativo. Ej.: B001-00000125
    [cliente_id] BIGINT NULL,
    [cliente_tipo_documento] NVARCHAR(20) NULL,
    [cliente_documento] NVARCHAR(15) NULL,
    [cliente_nombre] NVARCHAR(150) NULL,
    [cliente_direccion] NVARCHAR(200) NULL,
    [igv_porcentaje] DECIMAL(5,2) NOT NULL,
    [op_gravada] DECIMAL(12,2) NOT NULL,  -- Base imponible
    [igv] DECIMAL(12,2) NOT NULL,
    [total] DECIMAL(12,2) NOT NULL,
    [estado] NVARCHAR(7) NOT NULL CONSTRAINT [DF_comprobantes_estado] DEFAULT N'EMITIDO',
    [estado_sunat] NVARCHAR(9) NOT NULL CONSTRAINT [DF_comprobantes_estado_sunat] DEFAULT N'PENDIENTE',
    [fecha_emision] DATETIME2(6) NOT NULL,
    [motivo_anulacion] NVARCHAR(250) NULL,
    [fecha_creacion] DATETIME2(6) NULL,
    [fecha_actualizacion] DATETIME2(6) NULL,
    [usuario_creacion_id] BIGINT NULL,
    [usuario_actualizacion_id] BIGINT NULL,
    CONSTRAINT [PK_comprobantes] PRIMARY KEY ([id]),
    CONSTRAINT [CK_comprobantes_tipo] CHECK ([tipo] IN (N'TICKET', N'BOLETA', N'FACTURA')),
    CONSTRAINT [CK_comprobantes_estado] CHECK ([estado] IN (N'EMITIDO', N'ANULADO')),
    CONSTRAINT [CK_comprobantes_estado_sunat] CHECK ([estado_sunat] IN (N'NO_APLICA', N'PENDIENTE', N'ACEPTADO', N'RECHAZADO'))
);

CREATE TABLE dbo.[configuracion] (
    [clave] NVARCHAR(80) NOT NULL,
    [valor] NVARCHAR(500) NULL,
    [tipo] NVARCHAR(8) NOT NULL CONSTRAINT [DF_configuracion_tipo] DEFAULT N'TEXTO',
    [grupo] NVARCHAR(40) NOT NULL,
    [descripcion] NVARCHAR(250) NULL,
    [editable] BIT NOT NULL CONSTRAINT [DF_configuracion_editable] DEFAULT 1,
    [fecha_creacion] DATETIME2(6) NULL,
    [fecha_actualizacion] DATETIME2(6) NULL,
    [usuario_creacion_id] BIGINT NULL,
    [usuario_actualizacion_id] BIGINT NULL,
    CONSTRAINT [PK_configuracion] PRIMARY KEY ([clave]),
    CONSTRAINT [CK_configuracion_tipo] CHECK ([tipo] IN (N'TEXTO', N'NUMERO', N'BOOLEANO'))
);

CREATE TABLE dbo.[consumo_lote] (
    [id] BIGINT IDENTITY(1, 1) NOT NULL,
    [cantidad] DECIMAL(14,3) NULL,
    [costo_unitario] DECIMAL(14,4) NULL,
    [fecha] DATETIME2(6) NULL,
    [referencia_id] BIGINT NULL,
    [tipo_movimiento] NVARCHAR(8) NOT NULL,
    [almacen_id] BIGINT NULL,
    [lote_id] BIGINT NULL,
    [producto_id] BIGINT NULL,
    [fecha_creacion] DATETIME2(6) NULL,
    [fecha_actualizacion] DATETIME2(6) NULL,
    [usuario_creacion_id] BIGINT NULL,
    [usuario_actualizacion_id] BIGINT NULL,
    CONSTRAINT [PK_consumo_lote] PRIMARY KEY ([id]),
    CONSTRAINT [CK_consumo_lote_tipo_movimiento] CHECK ([tipo_movimiento] IN (N'INGRESO', N'SALIDA', N'TRASPASO', N'MERMA', N'CONSUMO', N'AJUSTE'))
);

CREATE TABLE dbo.[conversiones_unidad] (
    [id] BIGINT IDENTITY(1, 1) NOT NULL,
    [unidad_origen_id] BIGINT NOT NULL,
    [unidad_destino_id] BIGINT NOT NULL,
    [factor] DECIMAL(18,6) NOT NULL,  -- 1 origen = factor destino
    [producto_id] BIGINT NULL,
    [fecha_creacion] DATETIME2(6) NULL,
    [fecha_actualizacion] DATETIME2(6) NULL,
    [usuario_creacion_id] BIGINT NULL,
    [usuario_actualizacion_id] BIGINT NULL,
    CONSTRAINT [PK_conversiones_unidad] PRIMARY KEY ([id])
);

CREATE TABLE dbo.[detalle_merma] (
    [id] BIGINT IDENTITY(1, 1) NOT NULL,
    [cantidad] DECIMAL(14,3) NULL,
    [merma_id] BIGINT NULL,
    [producto_id] BIGINT NULL,
    [motivo_merma_id] BIGINT NULL,
    [precio_unitario] DECIMAL(14,4) NULL,
    [fecha_creacion] DATETIME2(6) NULL,
    [fecha_actualizacion] DATETIME2(6) NULL,
    [usuario_creacion_id] BIGINT NULL,
    [usuario_actualizacion_id] BIGINT NULL,
    CONSTRAINT [PK_detalle_merma] PRIMARY KEY ([id])
);

CREATE TABLE dbo.[detalle_movimiento] (
    [id] BIGINT IDENTITY(1, 1) NOT NULL,
    [cantidad] DECIMAL(14,3) NOT NULL,
    [stock_antes_destino] DECIMAL(14,3) NULL,
    [stock_antes_origen] DECIMAL(14,3) NULL,
    [stock_despues_destino] DECIMAL(14,3) NULL,
    [stock_despues_origen] DECIMAL(14,3) NULL,
    [movimiento_id] BIGINT NOT NULL,
    [producto_id] BIGINT NOT NULL,
    [fecha_creacion] DATETIME2(6) NULL,
    [fecha_actualizacion] DATETIME2(6) NULL,
    [usuario_creacion_id] BIGINT NULL,
    [usuario_actualizacion_id] BIGINT NULL,
    CONSTRAINT [PK_detalle_movimiento] PRIMARY KEY ([id])
);

CREATE TABLE dbo.[detalle_orden_compra] (
    [id] BIGINT IDENTITY(1, 1) NOT NULL,
    [cantidad] DECIMAL(14,3) NULL,
    [importe_total] DECIMAL(14,2) NULL,
    [metodo_pago] NVARCHAR(13) NULL,
    [precio_unitario] DECIMAL(14,4) NULL,
    [orden_compra_id] BIGINT NULL,
    [producto_id] BIGINT NULL,
    [fecha_creacion] DATETIME2(6) NULL,
    [fecha_actualizacion] DATETIME2(6) NULL,
    [usuario_creacion_id] BIGINT NULL,
    [usuario_actualizacion_id] BIGINT NULL,
    CONSTRAINT [PK_detalle_orden_compra] PRIMARY KEY ([id]),
    CONSTRAINT [CK_detalle_orden_compra_metodo_pago] CHECK ([metodo_pago] IN (N'EFECTIVO', N'TARJETA', N'TRANSFERENCIA', N'YAPE', N'PLIN', N'CREDITO'))
);

CREATE TABLE dbo.[detalle_salida] (
    [id] BIGINT IDENTITY(1, 1) NOT NULL,
    [cantidad_despacho] DECIMAL(14,3) NULL,
    [cantidad_pedido] DECIMAL(14,3) NULL,
    [producto_id] BIGINT NULL,
    [salida_id] BIGINT NULL,
    [lote_id] BIGINT NULL,
    [precio_unitario] DECIMAL(14,4) NULL,
    [fecha_creacion] DATETIME2(6) NULL,
    [fecha_actualizacion] DATETIME2(6) NULL,
    [usuario_creacion_id] BIGINT NULL,
    [usuario_actualizacion_id] BIGINT NULL,
    CONSTRAINT [PK_detalle_salida] PRIMARY KEY ([id])
);

CREATE TABLE dbo.[empresa] (
    [id] BIGINT IDENTITY(1, 1) NOT NULL,
    [razon_social] NVARCHAR(150) NOT NULL,
    [nombre_comercial] NVARCHAR(150) NULL,
    [ruc] NVARCHAR(11) NULL,
    [direccion] NVARCHAR(200) NULL,
    [telefono] NVARCHAR(30) NULL,
    [correo] NVARCHAR(120) NULL,
    [moneda] NCHAR(3) NOT NULL CONSTRAINT [DF_empresa_moneda] DEFAULT N'PEN',
    [fecha_creacion] DATETIME2(6) NULL,
    [fecha_actualizacion] DATETIME2(6) NULL,
    [usuario_creacion_id] BIGINT NULL,
    [usuario_actualizacion_id] BIGINT NULL,
    CONSTRAINT [PK_empresa] PRIMARY KEY ([id])
);

CREATE TABLE dbo.[locales] (
    [id] BIGINT IDENTITY(1, 1) NOT NULL,
    [activo] BIT NULL,
    [fecha_creacion] DATETIME2(6) NULL,
    [nombre] NVARCHAR(255) NULL,
    [ubicacion] NVARCHAR(255) NULL,
    [almacen_id] BIGINT NULL,
    [tiene_areas] BIT NULL,
    [fecha_actualizacion] DATETIME2(6) NULL,
    [usuario_creacion_id] BIGINT NULL,
    [usuario_actualizacion_id] BIGINT NULL,
    [sede_id] BIGINT NULL,
    CONSTRAINT [PK_locales] PRIMARY KEY ([id])
);

CREATE TABLE dbo.[mermas] (
    [id] BIGINT IDENTITY(1, 1) NOT NULL,
    [estado] NVARCHAR(10) NOT NULL CONSTRAINT [DF_mermas_estado] DEFAULT N'PENDIENTE',
    [fecha] DATETIME2(6) NULL,
    [observacion] NVARCHAR(255) NULL,
    [almacen_id] BIGINT NULL,
    [motivo_merma_id] BIGINT NULL,
    [usuario_id] BIGINT NULL,
    [fecha_creacion] DATETIME2(6) NULL,
    [fecha_actualizacion] DATETIME2(6) NULL,
    [usuario_creacion_id] BIGINT NULL,
    [usuario_actualizacion_id] BIGINT NULL,
    CONSTRAINT [PK_mermas] PRIMARY KEY ([id]),
    CONSTRAINT [CK_mermas_estado] CHECK ([estado] IN (N'PENDIENTE', N'CONFIRMADA', N'ANULADA'))
);

CREATE TABLE dbo.[mesas_restaurante] (
    [id] BIGINT IDENTITY(1, 1) NOT NULL,
    [activo] BIT NOT NULL,
    [nombre] NVARCHAR(100) NOT NULL,
    [numero] INT NOT NULL,
    [posicion_x] INT NULL,
    [posicion_y] INT NULL,
    [alto] INT NULL,
    [ancho] INT NULL,
    [fecha_creacion] DATETIME2(6) NULL,
    [fecha_actualizacion] DATETIME2(6) NULL,
    [usuario_creacion_id] BIGINT NULL,
    [usuario_actualizacion_id] BIGINT NULL,
    [sede_id] BIGINT NULL,
    CONSTRAINT [PK_mesas_restaurante] PRIMARY KEY ([id])
);

CREATE TABLE dbo.[motivos_merma] (
    [id] BIGINT IDENTITY(1, 1) NOT NULL,
    [descripcion] NVARCHAR(255) NULL,
    [nombre] NVARCHAR(255) NULL,
    [fecha_creacion] DATETIME2(6) NULL,
    [fecha_actualizacion] DATETIME2(6) NULL,
    [usuario_creacion_id] BIGINT NULL,
    [usuario_actualizacion_id] BIGINT NULL,
    CONSTRAINT [PK_motivos_merma] PRIMARY KEY ([id])
);

CREATE TABLE dbo.[movimientos] (
    [id] BIGINT IDENTITY(1, 1) NOT NULL,
    [cantidad] DECIMAL(14,3) NULL,
    [fecha] DATETIME2(6) NULL,
    [tipo] NVARCHAR(8) NOT NULL,
    [referencia_tipo] NVARCHAR(30) NULL,
    [referencia_id] BIGINT NULL,
    [almacen_id] BIGINT NULL,
    [almacen_destino_id] BIGINT NULL,
    [merma_id] BIGINT NULL,
    [orden_compra_id] BIGINT NULL,
    [producto_id] BIGINT NULL,
    [salida_id] BIGINT NULL,
    [usuario_id] BIGINT NULL,
    [areas_destino] NVARCHAR(255) NULL,
    [fecha_creacion] DATETIME2(6) NULL,
    [fecha_actualizacion] DATETIME2(6) NULL,
    [usuario_creacion_id] BIGINT NULL,
    [usuario_actualizacion_id] BIGINT NULL,
    CONSTRAINT [PK_movimientos] PRIMARY KEY ([id]),
    CONSTRAINT [CK_movimientos_tipo] CHECK ([tipo] IN (N'INGRESO', N'SALIDA', N'TRASPASO', N'MERMA', N'CONSUMO', N'AJUSTE'))
);

CREATE TABLE dbo.[notificacion_lectura] (
    [notificacion_id] BIGINT NOT NULL,
    [usuario_id] BIGINT NOT NULL,
    [fecha_lectura] DATETIME2(6) NOT NULL,
    CONSTRAINT [PK_notificacion_lectura] PRIMARY KEY ([notificacion_id], [usuario_id])
);

CREATE TABLE dbo.[notificaciones] (
    [id] BIGINT IDENTITY(1, 1) NOT NULL,
    [tipo] NVARCHAR(25) NOT NULL,
    [nivel] NVARCHAR(11) NOT NULL,
    [titulo] NVARCHAR(150) NOT NULL,
    [mensaje] NVARCHAR(500) NOT NULL,
    [permiso_requerido] NVARCHAR(80) NULL,  -- NULL = visible para todos
    [referencia_tipo] NVARCHAR(30) NULL,
    [referencia_id] BIGINT NULL,
    [resuelta] BIT NOT NULL CONSTRAINT [DF_notificaciones_resuelta] DEFAULT 0,  -- La condicion que la origino ya no se cumple
    [fecha] DATETIME2(6) NOT NULL,
    [fecha_resolucion] DATETIME2(6) NULL,
    CONSTRAINT [PK_notificaciones] PRIMARY KEY ([id]),
    CONSTRAINT [CK_notificaciones_tipo] CHECK ([tipo] IN (N'STOCK_BAJO', N'LOTE_POR_VENCER', N'PEDIDO_URGENTE', N'STOCK_RECETA_INSUFICIENTE', N'SISTEMA')),
    CONSTRAINT [CK_notificaciones_nivel] CHECK ([nivel] IN (N'INFO', N'ADVERTENCIA', N'CRITICO'))
);

CREATE TABLE dbo.[ordenes_compra] (
    [id] BIGINT IDENTITY(1, 1) NOT NULL,
    [estado] NVARCHAR(10) NOT NULL CONSTRAINT [DF_ordenes_compra_estado] DEFAULT N'PENDIENTE',
    [fecha] DATETIME2(6) NULL,
    [metodo_pago] NVARCHAR(13) NULL,
    [monto_total] DECIMAL(14,2) NULL,
    [almacen_id] BIGINT NULL,
    [creado_por] BIGINT NULL,
    [fecha_creacion] DATETIME2(6) NULL,
    [fecha_actualizacion] DATETIME2(6) NULL,
    [usuario_creacion_id] BIGINT NULL,
    [usuario_actualizacion_id] BIGINT NULL,
    [proveedor_id] BIGINT NULL,
    CONSTRAINT [PK_ordenes_compra] PRIMARY KEY ([id]),
    CONSTRAINT [CK_ordenes_compra_estado] CHECK ([estado] IN (N'PENDIENTE', N'CONFIRMADA', N'ANULADA')),
    CONSTRAINT [CK_ordenes_compra_metodo_pago] CHECK ([metodo_pago] IN (N'EFECTIVO', N'TARJETA', N'TRANSFERENCIA', N'YAPE', N'PLIN', N'CREDITO'))
);

CREATE TABLE dbo.[pagos] (
    [id] BIGINT IDENTITY(1, 1) NOT NULL,
    [pedido_id] BIGINT NOT NULL,
    [metodo] NVARCHAR(13) NOT NULL,
    [monto] DECIMAL(12,2) NOT NULL,  -- Parte de la cuenta que cubre este pago
    [monto_recibido] DECIMAL(12,2) NULL,  -- Solo efectivo: lo que entrego el cliente
    [vuelto] DECIMAL(12,2) NULL,
    [referencia] NVARCHAR(100) NULL,  -- Numero de operacion de tarjeta, yape, etc.
    [caja_turno_id] BIGINT NULL,
    [usuario_id] BIGINT NULL,
    [fecha] DATETIME2(6) NOT NULL,
    [fecha_creacion] DATETIME2(6) NULL,
    [fecha_actualizacion] DATETIME2(6) NULL,
    [usuario_creacion_id] BIGINT NULL,
    [usuario_actualizacion_id] BIGINT NULL,
    CONSTRAINT [PK_pagos] PRIMARY KEY ([id]),
    CONSTRAINT [CK_pagos_metodo] CHECK ([metodo] IN (N'EFECTIVO', N'TARJETA', N'TRANSFERENCIA', N'YAPE', N'PLIN', N'CREDITO'))
);

CREATE TABLE dbo.[pedido_detalle] (
    [id] BIGINT IDENTITY(1, 1) NOT NULL,
    [pedido_id] BIGINT NOT NULL,
    [carta_id] BIGINT NULL,
    [nombre] NVARCHAR(150) NOT NULL,  -- Copia del nombre al momento del pedido
    [nota] NVARCHAR(250) NULL,  -- Indicacion del comensal: sin aji, sin cebolla...
    [cantidad] DECIMAL(10,2) NOT NULL CONSTRAINT [DF_pedido_detalle_cantidad] DEFAULT 1.00,
    [precio_unitario] DECIMAL(12,2) NOT NULL,  -- Copia del precio al momento del pedido
    [subtotal] DECIMAL(12,2) NOT NULL,
    [estado_cocina] NVARCHAR(10) NOT NULL CONSTRAINT [DF_pedido_detalle_estado_cocina] DEFAULT N'RECIBIDO',
    [fecha_envio] DATETIME2(6) NULL,  -- Inicio del contador de espera
    [fecha_listo] DATETIME2(6) NULL,  -- Entrega: congela el contador
    [anulado] BIT NOT NULL CONSTRAINT [DF_pedido_detalle_anulado] DEFAULT 0,
    [fecha_creacion] DATETIME2(6) NULL,
    [fecha_actualizacion] DATETIME2(6) NULL,
    [usuario_creacion_id] BIGINT NULL,
    [usuario_actualizacion_id] BIGINT NULL,
    CONSTRAINT [PK_pedido_detalle] PRIMARY KEY ([id]),
    CONSTRAINT [CK_pedido_detalle_estado_cocina] CHECK ([estado_cocina] IN (N'RECIBIDO', N'PREPARANDO', N'LISTO'))
);

CREATE TABLE dbo.[pedidos] (
    [id] BIGINT IDENTITY(1, 1) NOT NULL,
    [sede_id] BIGINT NOT NULL,
    [mesa_id] BIGINT NULL,  -- NULL para pedidos para llevar o delivery
    [mozo_id] BIGINT NULL,
    [cliente_id] BIGINT NULL,
    [tipo] NVARCHAR(11) NOT NULL CONSTRAINT [DF_pedidos_tipo] DEFAULT N'MESA',
    [estado] NVARCHAR(7) NOT NULL CONSTRAINT [DF_pedidos_estado] DEFAULT N'ABIERTO',
    [fecha_apertura] DATETIME2(6) NOT NULL,
    [fecha_cierre] DATETIME2(6) NULL,
    [subtotal] DECIMAL(12,2) NOT NULL CONSTRAINT [DF_pedidos_subtotal] DEFAULT 0.00,
    [descuento] DECIMAL(12,2) NOT NULL CONSTRAINT [DF_pedidos_descuento] DEFAULT 0.00,
    [total] DECIMAL(12,2) NOT NULL CONSTRAINT [DF_pedidos_total] DEFAULT 0.00,
    [observacion] NVARCHAR(250) NULL,
    [motivo_anulacion] NVARCHAR(250) NULL,
    [fecha_creacion] DATETIME2(6) NULL,
    [fecha_actualizacion] DATETIME2(6) NULL,
    [usuario_creacion_id] BIGINT NULL,
    [usuario_actualizacion_id] BIGINT NULL,
    CONSTRAINT [PK_pedidos] PRIMARY KEY ([id]),
    CONSTRAINT [CK_pedidos_tipo] CHECK ([tipo] IN (N'MESA', N'PARA_LLEVAR', N'DELIVERY')),
    CONSTRAINT [CK_pedidos_estado] CHECK ([estado] IN (N'ABIERTO', N'CERRADO', N'ANULADO'))
);

CREATE TABLE dbo.[permisos] (
    [id] BIGINT IDENTITY(1, 1) NOT NULL,
    [accion] NVARCHAR(50) NOT NULL,
    [activo] BIT NOT NULL,
    [codigo] NVARCHAR(80) NOT NULL,
    [descripcion] NVARCHAR(150) NULL,
    [modulo] NVARCHAR(50) NOT NULL,
    [fecha_creacion] DATETIME2(6) NULL,
    [fecha_actualizacion] DATETIME2(6) NULL,
    [usuario_creacion_id] BIGINT NULL,
    [usuario_actualizacion_id] BIGINT NULL,
    CONSTRAINT [PK_permisos] PRIMARY KEY ([id])
);

CREATE TABLE dbo.[producto_precio_historial] (
    [id] BIGINT IDENTITY(1, 1) NOT NULL,
    [producto_id] BIGINT NOT NULL,
    [precio_anterior] DECIMAL(14,4) NULL,
    [precio_nuevo] DECIMAL(14,4) NOT NULL,
    [origen] NVARCHAR(13) NOT NULL,
    [referencia_id] BIGINT NULL,
    [fecha] DATETIME2(6) NOT NULL,
    [fecha_creacion] DATETIME2(6) NULL,
    [fecha_actualizacion] DATETIME2(6) NULL,
    [usuario_creacion_id] BIGINT NULL,
    [usuario_actualizacion_id] BIGINT NULL,
    CONSTRAINT [PK_producto_precio_historial] PRIMARY KEY ([id]),
    CONSTRAINT [CK_producto_precio_historial_origen] CHECK ([origen] IN (N'MANUAL', N'ORDEN_COMPRA', N'CARGA_INICIAL'))
);

CREATE TABLE dbo.[productos] (
    [id] BIGINT IDENTITY(1, 1) NOT NULL,
    [activo] BIT NOT NULL,
    [descripcion] NVARCHAR(180) NULL,
    [fecha_creacion] DATETIME2(6) NULL,
    [nombre] NVARCHAR(80) NOT NULL,
    [precio_actual] DECIMAL(14,4) NOT NULL,
    [stock_minimo] DECIMAL(14,3) NOT NULL,
    [unidad_medida] NVARCHAR(20) NOT NULL,
    [unidad_medida_id] BIGINT NULL,
    [categoria_id] BIGINT NOT NULL,
    [fecha_actualizacion] DATETIME2(6) NULL,
    [usuario_creacion_id] BIGINT NULL,
    [usuario_actualizacion_id] BIGINT NULL,
    CONSTRAINT [PK_productos] PRIMARY KEY ([id])
);

CREATE TABLE dbo.[proveedor_producto] (
    [id] BIGINT IDENTITY(1, 1) NOT NULL,
    [proveedor_id] BIGINT NOT NULL,
    [producto_id] BIGINT NOT NULL,
    [precio_referencial] DECIMAL(14,4) NULL,
    [tiempo_entrega_dias] INT NULL,
    [codigo_proveedor] NVARCHAR(50) NULL,  -- Codigo con el que el proveedor identifica el producto
    [preferido] BIT NOT NULL CONSTRAINT [DF_proveedor_producto_preferido] DEFAULT 0,
    [activo] BIT NOT NULL CONSTRAINT [DF_proveedor_producto_activo] DEFAULT 1,
    [fecha_creacion] DATETIME2(6) NULL,
    [fecha_actualizacion] DATETIME2(6) NULL,
    [usuario_creacion_id] BIGINT NULL,
    [usuario_actualizacion_id] BIGINT NULL,
    CONSTRAINT [PK_proveedor_producto] PRIMARY KEY ([id])
);

CREATE TABLE dbo.[proveedores] (
    [id] BIGINT IDENTITY(1, 1) NOT NULL,
    [activo] BIT NULL,
    [correo] NVARCHAR(255) NULL,
    [direccion] NVARCHAR(255) NULL,
    [fecha_creacion] DATETIME2(6) NULL,
    [nombre] NVARCHAR(255) NULL,
    [ruc] NVARCHAR(255) NULL,
    [telefono] NVARCHAR(255) NULL,
    [condicion_sunat] NVARCHAR(255) NULL,
    [estado_sunat] NVARCHAR(255) NULL,
    [fecha_actualizacion] DATETIME2(6) NULL,
    [usuario_creacion_id] BIGINT NULL,
    [usuario_actualizacion_id] BIGINT NULL,
    CONSTRAINT [PK_proveedores] PRIMARY KEY ([id])
);

CREATE TABLE dbo.[receta_detalle] (
    [id] BIGINT IDENTITY(1, 1) NOT NULL,
    [receta_id] BIGINT NOT NULL,
    [producto_id] BIGINT NOT NULL,
    [unidad_medida_id] BIGINT NOT NULL,  -- Unidad en que se expresa la cantidad (puede diferir de la del producto)
    [cantidad] DECIMAL(14,3) NOT NULL,
    [merma_porcentaje] DECIMAL(5,2) NOT NULL CONSTRAINT [DF_receta_detalle_merma_porcentaje] DEFAULT 0.00,  -- Desperdicio esperado al preparar
    [fecha_creacion] DATETIME2(6) NULL,
    [fecha_actualizacion] DATETIME2(6) NULL,
    [usuario_creacion_id] BIGINT NULL,
    [usuario_actualizacion_id] BIGINT NULL,
    CONSTRAINT [PK_receta_detalle] PRIMARY KEY ([id])
);

CREATE TABLE dbo.[recetas] (
    [id] BIGINT IDENTITY(1, 1) NOT NULL,
    [carta_id] BIGINT NOT NULL,
    [rendimiento] DECIMAL(10,2) NOT NULL CONSTRAINT [DF_recetas_rendimiento] DEFAULT 1.00,  -- Porciones que produce la receta
    [preparacion] NVARCHAR(MAX) NULL,
    [activo] BIT NOT NULL CONSTRAINT [DF_recetas_activo] DEFAULT 1,
    [fecha_creacion] DATETIME2(6) NULL,
    [fecha_actualizacion] DATETIME2(6) NULL,
    [usuario_creacion_id] BIGINT NULL,
    [usuario_actualizacion_id] BIGINT NULL,
    CONSTRAINT [PK_recetas] PRIMARY KEY ([id])
);

CREATE TABLE dbo.[reservas] (
    [id] BIGINT IDENTITY(1, 1) NOT NULL,
    [sede_id] BIGINT NOT NULL,
    [cliente_id] BIGINT NULL,
    [mesa_id] BIGINT NULL,
    [nombre_contacto] NVARCHAR(150) NOT NULL,
    [telefono] NVARCHAR(30) NULL,
    [fecha_hora] DATETIME2(6) NOT NULL,
    [personas] INT NOT NULL,
    [estado] NVARCHAR(10) NOT NULL CONSTRAINT [DF_reservas_estado] DEFAULT N'PENDIENTE',
    [observacion] NVARCHAR(250) NULL,
    [fecha_creacion] DATETIME2(6) NULL,
    [fecha_actualizacion] DATETIME2(6) NULL,
    [usuario_creacion_id] BIGINT NULL,
    [usuario_actualizacion_id] BIGINT NULL,
    CONSTRAINT [PK_reservas] PRIMARY KEY ([id]),
    CONSTRAINT [CK_reservas_estado] CHECK ([estado] IN (N'PENDIENTE', N'CONFIRMADA', N'SENTADA', N'CANCELADA', N'NO_ASISTIO'))
);

CREATE TABLE dbo.[rol_permiso] (
    [rol_id] BIGINT NOT NULL,
    [permiso_id] BIGINT NOT NULL
);

CREATE TABLE dbo.[roles] (
    [id] BIGINT IDENTITY(1, 1) NOT NULL,
    [activo] BIT NOT NULL,
    [descripcion] NVARCHAR(150) NULL,
    [es_sistema] BIT NOT NULL,
    [fecha_creacion] DATETIME2(6) NOT NULL,
    [nombre] NVARCHAR(50) NOT NULL,
    [fecha_actualizacion] DATETIME2(6) NULL,
    [usuario_creacion_id] BIGINT NULL,
    [usuario_actualizacion_id] BIGINT NULL,
    CONSTRAINT [PK_roles] PRIMARY KEY ([id])
);

CREATE TABLE dbo.[salidas] (
    [id] BIGINT IDENTITY(1, 1) NOT NULL,
    [estado] NVARCHAR(10) NOT NULL CONSTRAINT [DF_salidas_estado] DEFAULT N'PENDIENTE',
    [fecha] DATETIME2(6) NULL,
    [tipo_destino] NVARCHAR(7) NULL,
    [almacen_destino_id] BIGINT NULL,
    [almacen_id] BIGINT NULL,
    [local_id] BIGINT NULL,
    [usuario_id] BIGINT NULL,
    [areas_destino] NVARCHAR(255) NULL,
    [fecha_creacion] DATETIME2(6) NULL,
    [fecha_actualizacion] DATETIME2(6) NULL,
    [usuario_creacion_id] BIGINT NULL,
    [usuario_actualizacion_id] BIGINT NULL,
    CONSTRAINT [PK_salidas] PRIMARY KEY ([id]),
    CONSTRAINT [CK_salidas_estado] CHECK ([estado] IN (N'PENDIENTE', N'CONFIRMADA', N'ANULADA')),
    CONSTRAINT [CK_salidas_tipo_destino] CHECK ([tipo_destino] IN (N'LOCAL', N'ALMACEN'))
);

CREATE TABLE dbo.[sedes] (
    [id] BIGINT IDENTITY(1, 1) NOT NULL,
    [empresa_id] BIGINT NOT NULL,
    [nombre] NVARCHAR(100) NOT NULL,
    [direccion] NVARCHAR(200) NULL,
    [telefono] NVARCHAR(30) NULL,
    [activo] BIT NOT NULL CONSTRAINT [DF_sedes_activo] DEFAULT 1,
    [fecha_creacion] DATETIME2(6) NULL,
    [fecha_actualizacion] DATETIME2(6) NULL,
    [usuario_creacion_id] BIGINT NULL,
    [usuario_actualizacion_id] BIGINT NULL,
    CONSTRAINT [PK_sedes] PRIMARY KEY ([id])
);

CREATE TABLE dbo.[series_comprobante] (
    [id] BIGINT IDENTITY(1, 1) NOT NULL,
    [sede_id] BIGINT NOT NULL,
    [tipo] NVARCHAR(7) NOT NULL,
    [serie] NVARCHAR(4) NOT NULL,
    [ultimo_correlativo] INT NOT NULL CONSTRAINT [DF_series_comprobante_ultimo_correlativo] DEFAULT 0,
    [activo] BIT NOT NULL CONSTRAINT [DF_series_comprobante_activo] DEFAULT 1,
    [fecha_creacion] DATETIME2(6) NULL,
    [fecha_actualizacion] DATETIME2(6) NULL,
    [usuario_creacion_id] BIGINT NULL,
    [usuario_actualizacion_id] BIGINT NULL,
    CONSTRAINT [PK_series_comprobante] PRIMARY KEY ([id]),
    CONSTRAINT [CK_series_comprobante_tipo] CHECK ([tipo] IN (N'TICKET', N'BOLETA', N'FACTURA'))
);

CREATE TABLE dbo.[sesiones_usuario] (
    [id] BIGINT IDENTITY(1, 1) NOT NULL,
    [usuario_id] BIGINT NOT NULL,
    [session_id] NVARCHAR(100) NOT NULL,
    [ip] NVARCHAR(45) NULL,
    [user_agent] NVARCHAR(255) NULL,
    [fecha_inicio] DATETIME2(6) NOT NULL,
    [ultima_actividad] DATETIME2(6) NOT NULL,
    [fecha_fin] DATETIME2(6) NULL,
    [activa] BIT NOT NULL CONSTRAINT [DF_sesiones_usuario_activa] DEFAULT 1,
    [motivo_cierre] NVARCHAR(8) NULL,
    CONSTRAINT [PK_sesiones_usuario] PRIMARY KEY ([id]),
    CONSTRAINT [CK_sesiones_usuario_motivo_cierre] CHECK ([motivo_cierre] IN (N'LOGOUT', N'EXPIRADA', N'FORZADA'))
);

CREATE TABLE dbo.[stock] (
    [id] BIGINT IDENTITY(1, 1) NOT NULL,
    [cantidad] DECIMAL(14,3) NULL,
    [ultima_actualizacion] DATETIME2(6) NULL,
    [almacen_id] BIGINT NOT NULL,
    [producto_id] BIGINT NOT NULL,
    [proveedor_id] BIGINT NULL,
    [fecha_creacion] DATETIME2(6) NULL,
    [fecha_actualizacion] DATETIME2(6) NULL,
    [usuario_creacion_id] BIGINT NULL,
    [usuario_actualizacion_id] BIGINT NULL,
    CONSTRAINT [PK_stock] PRIMARY KEY ([id])
);

CREATE TABLE dbo.[stock_lote] (
    [lote_id] BIGINT IDENTITY(1, 1) NOT NULL,
    [activo] BIT NULL,
    [cantidad_disponible] DECIMAL(14,3) NULL,
    [cantidad_inicial] DECIMAL(14,3) NULL,
    [costo_unitario] DECIMAL(14,4) NULL,
    [fecha_ingreso] DATETIME2(6) NULL,
    [fecha_vencimiento] DATETIME2(6) NULL,
    [almacen_id] BIGINT NULL,
    [producto_id] BIGINT NULL,
    [codigo_lote] NVARCHAR(255) NULL,
    [fecha_creacion] DATETIME2(6) NULL,
    [fecha_actualizacion] DATETIME2(6) NULL,
    [usuario_creacion_id] BIGINT NULL,
    [usuario_actualizacion_id] BIGINT NULL,
    CONSTRAINT [PK_stock_lote] PRIMARY KEY ([lote_id])
);

CREATE TABLE dbo.[turnos_trabajo] (
    [id] BIGINT IDENTITY(1, 1) NOT NULL,
    [sede_id] BIGINT NOT NULL,
    [usuario_id] BIGINT NOT NULL,
    [tipo] NVARCHAR(13) NOT NULL,
    [inicio_programado] DATETIME2(6) NOT NULL,
    [fin_programado] DATETIME2(6) NOT NULL,
    [entrada_real] DATETIME2(6) NULL,
    [salida_real] DATETIME2(6) NULL,
    [estado] NVARCHAR(10) NOT NULL CONSTRAINT [DF_turnos_trabajo_estado] DEFAULT N'PROGRAMADO',
    [observacion] NVARCHAR(250) NULL,
    [fecha_creacion] DATETIME2(6) NULL,
    [fecha_actualizacion] DATETIME2(6) NULL,
    [usuario_creacion_id] BIGINT NULL,
    [usuario_actualizacion_id] BIGINT NULL,
    CONSTRAINT [PK_turnos_trabajo] PRIMARY KEY ([id]),
    CONSTRAINT [CK_turnos_trabajo_tipo] CHECK ([tipo] IN (N'MANANA', N'TARDE', N'NOCHE', N'PERSONALIZADO')),
    CONSTRAINT [CK_turnos_trabajo_estado] CHECK ([estado] IN (N'PROGRAMADO', N'EN_CURSO', N'FINALIZADO', N'AUSENTE'))
);

CREATE TABLE dbo.[unidades_medida] (
    [id] BIGINT IDENTITY(1, 1) NOT NULL,
    [codigo] NVARCHAR(20) NOT NULL,
    [nombre] NVARCHAR(60) NOT NULL,
    [tipo] NVARCHAR(8) NOT NULL CONSTRAINT [DF_unidades_medida_tipo] DEFAULT N'UNIDAD',
    [activo] BIT NOT NULL CONSTRAINT [DF_unidades_medida_activo] DEFAULT 1,
    [fecha_creacion] DATETIME2(6) NULL,
    [fecha_actualizacion] DATETIME2(6) NULL,
    [usuario_creacion_id] BIGINT NULL,
    [usuario_actualizacion_id] BIGINT NULL,
    CONSTRAINT [PK_unidades_medida] PRIMARY KEY ([id]),
    CONSTRAINT [CK_unidades_medida_tipo] CHECK ([tipo] IN (N'MASA', N'VOLUMEN', N'UNIDAD', N'LONGITUD', N'OTRO'))
);

CREATE TABLE dbo.[usuario_almacen] (
    [usuario_id] BIGINT NOT NULL,
    [almacen_id] BIGINT NOT NULL
);

CREATE TABLE dbo.[usuarios] (
    [id] BIGINT IDENTITY(1, 1) NOT NULL,
    [activo] BIT NOT NULL,
    [apellido] NVARCHAR(80) NOT NULL,
    [correo] NVARCHAR(120) NULL,
    [dni] NVARCHAR(20) NULL,
    [fecha_creacion] DATETIME2(6) NOT NULL,
    [nombre] NVARCHAR(80) NOT NULL,
    [password] NVARCHAR(255) NOT NULL,
    [puede_salida_entre_almacenes] BIT NOT NULL,
    [telefono] NVARCHAR(20) NULL,
    [ultimo_acceso] DATETIME2(6) NULL,
    [username] NVARCHAR(50) NOT NULL,
    [rol_id] BIGINT NOT NULL,
    [fecha_actualizacion] DATETIME2(6) NULL,
    [usuario_creacion_id] BIGINT NULL,
    [usuario_actualizacion_id] BIGINT NULL,
    [intentos_fallidos] INT NOT NULL CONSTRAINT [DF_usuarios_intentos_fallidos] DEFAULT 0,
    [bloqueado_hasta] DATETIME2(6) NULL,
    CONSTRAINT [PK_usuarios] PRIMARY KEY ([id])
);

-- ---------------------------------------------------------------------
--  INDICES
-- ---------------------------------------------------------------------
CREATE INDEX [fk_almacenes_sede] ON dbo.[almacenes] ([sede_id]);
CREATE INDEX [FKi34g1nmbglpq6769gc1na4sql] ON dbo.[areas] ([local_id]);
CREATE INDEX [idx_auditoria_registro] ON dbo.[auditoria_log] ([tabla], [registro_id]);
CREATE INDEX [idx_auditoria_fecha] ON dbo.[auditoria_log] ([fecha]);
CREATE INDEX [idx_auditoria_usuario_fecha] ON dbo.[auditoria_log] ([usuario_id], [fecha]);
CREATE INDEX [fk_caja_mov_turno] ON dbo.[caja_movimientos] ([caja_turno_id]);
CREATE INDEX [fk_caja_mov_usuario] ON dbo.[caja_movimientos] ([usuario_id]);
CREATE INDEX [idx_caja_sede_estado] ON dbo.[caja_turnos] ([sede_id], [estado]);
CREATE INDEX [fk_caja_usuario_apertura] ON dbo.[caja_turnos] ([usuario_apertura_id]);
CREATE INDEX [fk_caja_usuario_cierre] ON dbo.[caja_turnos] ([usuario_cierre_id]);
CREATE UNIQUE INDEX [uk_clientes_documento] ON dbo.[clientes] ([tipo_documento], [numero_documento]) WHERE [numero_documento] IS NOT NULL;
CREATE INDEX [idx_clientes_nombre] ON dbo.[clientes] ([nombre]);
CREATE UNIQUE INDEX [uk_comprobantes_numero] ON dbo.[comprobantes] ([numero]);
CREATE INDEX [idx_comprobantes_fecha] ON dbo.[comprobantes] ([fecha_emision]);
CREATE INDEX [fk_comprobantes_pedido] ON dbo.[comprobantes] ([pedido_id]);
CREATE INDEX [fk_comprobantes_serie] ON dbo.[comprobantes] ([serie_id]);
CREATE INDEX [fk_comprobantes_cliente] ON dbo.[comprobantes] ([cliente_id]);
CREATE INDEX [FK387w1825obo3wbnv7d1p75l1o] ON dbo.[consumo_lote] ([almacen_id]);
CREATE INDEX [FKhdnn6d6d7oclebkf4jusbiw54] ON dbo.[consumo_lote] ([lote_id]);
CREATE INDEX [FKfwk3jh67poxtk5xre3jhisbrc] ON dbo.[consumo_lote] ([producto_id]);
CREATE INDEX [idx_consumo_lote_referencia] ON dbo.[consumo_lote] ([tipo_movimiento], [referencia_id]);
CREATE UNIQUE INDEX [uk_conversion] ON dbo.[conversiones_unidad] ([unidad_origen_id], [unidad_destino_id], [producto_id]) WHERE [producto_id] IS NOT NULL;
CREATE INDEX [fk_conversion_destino] ON dbo.[conversiones_unidad] ([unidad_destino_id]);
CREATE INDEX [fk_conversion_producto] ON dbo.[conversiones_unidad] ([producto_id]);
CREATE INDEX [FKkkyp60cdpqbc336uc2bqowmn6] ON dbo.[detalle_merma] ([merma_id]);
CREATE INDEX [FKl2iitkgeb8psbgxdy2ln5scni] ON dbo.[detalle_merma] ([producto_id]);
CREATE INDEX [FKnq55xfuhik3p4w7d3i2j93l11] ON dbo.[detalle_merma] ([motivo_merma_id]);
CREATE INDEX [FKnf3xt9br738q2o7thd6fjuhc0] ON dbo.[detalle_movimiento] ([movimiento_id]);
CREATE INDEX [FK2s5fpe2sowghv3janv7a1ahr4] ON dbo.[detalle_movimiento] ([producto_id]);
CREATE INDEX [FKhyqogg2gbjqnv946oqkop2dsb] ON dbo.[detalle_orden_compra] ([orden_compra_id]);
CREATE INDEX [FK74dm3cxeca26yr4uew367wh5s] ON dbo.[detalle_orden_compra] ([producto_id]);
CREATE INDEX [FKn5bd3w3vman29clqlrs7kf1e9] ON dbo.[detalle_salida] ([producto_id]);
CREATE INDEX [FKlobr2toqx0as6islbw8px3cg7] ON dbo.[detalle_salida] ([salida_id]);
CREATE INDEX [FKjn3nmely7infnkc5pvpeuqqui] ON dbo.[detalle_salida] ([lote_id]);
CREATE INDEX [FKe14n11k9kafkrjcexdh6gr08t] ON dbo.[locales] ([almacen_id]);
CREATE INDEX [fk_locales_sede] ON dbo.[locales] ([sede_id]);
CREATE INDEX [FK7mr062bj4hxlek7swwjwrd2dw] ON dbo.[mermas] ([almacen_id]);
CREATE INDEX [FKmyjymnj40r1wnd9883a1ip00e] ON dbo.[mermas] ([motivo_merma_id]);
CREATE INDEX [FKns8xuyalff7s4yb9pmr59f9sy] ON dbo.[mermas] ([usuario_id]);
CREATE INDEX [idx_mermas_estado_fecha] ON dbo.[mermas] ([estado], [fecha]);
CREATE UNIQUE INDEX [UKhptoni3ak9c3m3ttg7cksw9ig] ON dbo.[mesas_restaurante] ([numero]);
CREATE INDEX [fk_mesas_sede] ON dbo.[mesas_restaurante] ([sede_id]);
CREATE INDEX [FKm2miu08yy320twoqiu99kwpor] ON dbo.[movimientos] ([almacen_id]);
CREATE INDEX [FKk6jx9y0sn25tnqkqfngisw8tq] ON dbo.[movimientos] ([almacen_destino_id]);
CREATE INDEX [FKpw88wsme414ut7m562rkbx0la] ON dbo.[movimientos] ([merma_id]);
CREATE INDEX [FKmtxa49ut6sgelx5wj72yuonuu] ON dbo.[movimientos] ([orden_compra_id]);
CREATE INDEX [FK114r6r1i2sn7g9i8qtou9ui8s] ON dbo.[movimientos] ([producto_id]);
CREATE INDEX [FKch9pj3tdwfcqv3ylqpqgk5p7c] ON dbo.[movimientos] ([salida_id]);
CREATE INDEX [FK2ofduyqqwmyyf07vue5g6iv7m] ON dbo.[movimientos] ([usuario_id]);
CREATE INDEX [idx_movimientos_referencia] ON dbo.[movimientos] ([referencia_tipo], [referencia_id]);
CREATE INDEX [idx_movimientos_fecha] ON dbo.[movimientos] ([fecha]);
CREATE INDEX [idx_movimientos_tipo_fecha] ON dbo.[movimientos] ([tipo], [fecha]);
CREATE INDEX [fk_lectura_usuario] ON dbo.[notificacion_lectura] ([usuario_id]);
CREATE INDEX [idx_notificaciones_pendientes] ON dbo.[notificaciones] ([resuelta], [fecha]);
CREATE INDEX [idx_notificaciones_referencia] ON dbo.[notificaciones] ([tipo], [referencia_tipo], [referencia_id]);
CREATE INDEX [FKcvlwm5flgimm0v419b0sf67hl] ON dbo.[ordenes_compra] ([almacen_id]);
CREATE INDEX [FK9iptd23jc1q24vtern9lkaesy] ON dbo.[ordenes_compra] ([creado_por]);
CREATE INDEX [idx_ordenes_estado_fecha] ON dbo.[ordenes_compra] ([estado], [fecha]);
CREATE INDEX [fk_ordenes_proveedor] ON dbo.[ordenes_compra] ([proveedor_id]);
CREATE INDEX [idx_pagos_fecha_metodo] ON dbo.[pagos] ([fecha], [metodo]);
CREATE INDEX [fk_pagos_pedido] ON dbo.[pagos] ([pedido_id]);
CREATE INDEX [fk_pagos_caja] ON dbo.[pagos] ([caja_turno_id]);
CREATE INDEX [fk_pagos_usuario] ON dbo.[pagos] ([usuario_id]);
CREATE INDEX [idx_detalle_cocina] ON dbo.[pedido_detalle] ([estado_cocina], [fecha_envio]);
CREATE INDEX [fk_detalle_pedido] ON dbo.[pedido_detalle] ([pedido_id]);
CREATE INDEX [fk_detalle_carta] ON dbo.[pedido_detalle] ([carta_id]);
CREATE INDEX [idx_pedidos_estado_fecha] ON dbo.[pedidos] ([estado], [fecha_apertura]);
CREATE INDEX [idx_pedidos_mesa_estado] ON dbo.[pedidos] ([mesa_id], [estado]);
CREATE INDEX [idx_pedidos_mozo_fecha] ON dbo.[pedidos] ([mozo_id], [fecha_apertura]);
CREATE INDEX [fk_pedidos_sede] ON dbo.[pedidos] ([sede_id]);
CREATE INDEX [fk_pedidos_cliente] ON dbo.[pedidos] ([cliente_id]);
CREATE UNIQUE INDEX [UKqd54p03hosdl6igbhtn1o1r3l] ON dbo.[permisos] ([codigo]);
CREATE INDEX [idx_precio_historial_producto] ON dbo.[producto_precio_historial] ([producto_id], [fecha]);
CREATE INDEX [FK2fwq10nwymfv7fumctxt9vpgb] ON dbo.[productos] ([categoria_id]);
CREATE INDEX [idx_productos_nombre] ON dbo.[productos] ([nombre]);
CREATE INDEX [idx_productos_activo] ON dbo.[productos] ([activo]);
CREATE INDEX [fk_productos_unidad] ON dbo.[productos] ([unidad_medida_id]);
CREATE UNIQUE INDEX [uk_proveedor_producto] ON dbo.[proveedor_producto] ([proveedor_id], [producto_id]);
CREATE INDEX [fk_prov_prod_producto] ON dbo.[proveedor_producto] ([producto_id]);
CREATE INDEX [idx_proveedores_ruc] ON dbo.[proveedores] ([ruc]);
CREATE INDEX [idx_proveedores_nombre] ON dbo.[proveedores] ([nombre]);
CREATE UNIQUE INDEX [uk_receta_producto] ON dbo.[receta_detalle] ([receta_id], [producto_id]);
CREATE INDEX [fk_receta_det_producto] ON dbo.[receta_detalle] ([producto_id]);
CREATE INDEX [fk_receta_det_unidad] ON dbo.[receta_detalle] ([unidad_medida_id]);
CREATE UNIQUE INDEX [uk_recetas_carta] ON dbo.[recetas] ([carta_id]);
CREATE INDEX [idx_reservas_sede_fecha] ON dbo.[reservas] ([sede_id], [fecha_hora]);
CREATE INDEX [fk_reservas_cliente] ON dbo.[reservas] ([cliente_id]);
CREATE INDEX [fk_reservas_mesa] ON dbo.[reservas] ([mesa_id]);
CREATE INDEX [FK1cuj3yod3ci90fds9hv6dfed7] ON dbo.[rol_permiso] ([permiso_id]);
CREATE INDEX [FKsfps2dfuosroh7vg5bihe13y1] ON dbo.[rol_permiso] ([rol_id]);
CREATE UNIQUE INDEX [UKldv0v52e0udsh2h1rs0r0gw1n] ON dbo.[roles] ([nombre]);
CREATE INDEX [FKivv82357g9yopx9p7o7r7sbw] ON dbo.[salidas] ([almacen_destino_id]);
CREATE INDEX [FK5cks8axufty2wc92189g6yxv] ON dbo.[salidas] ([almacen_id]);
CREATE INDEX [FKsmdh1cwywcuqmf6ajne1h156e] ON dbo.[salidas] ([local_id]);
CREATE INDEX [FKdmonpwpoofqmdrwpfhtxihgdd] ON dbo.[salidas] ([usuario_id]);
CREATE INDEX [idx_salidas_estado_fecha] ON dbo.[salidas] ([estado], [fecha]);
CREATE INDEX [fk_sedes_empresa] ON dbo.[sedes] ([empresa_id]);
CREATE UNIQUE INDEX [uk_series_serie] ON dbo.[series_comprobante] ([serie]);
CREATE INDEX [fk_series_sede] ON dbo.[series_comprobante] ([sede_id]);
CREATE INDEX [idx_sesiones_session] ON dbo.[sesiones_usuario] ([session_id]);
CREATE INDEX [idx_sesiones_activa_usuario] ON dbo.[sesiones_usuario] ([activa], [usuario_id]);
CREATE INDEX [fk_sesiones_usuario] ON dbo.[sesiones_usuario] ([usuario_id]);
CREATE UNIQUE INDEX [UKdwt5fuiii4qxq2tmt93icwhci] ON dbo.[stock] ([almacen_id], [producto_id]);
CREATE INDEX [FKp1b1f0ghvhgcwe4xyvjghectj] ON dbo.[stock] ([producto_id]);
CREATE INDEX [FKniulcqv2swrxamph72kfnb1mv] ON dbo.[stock] ([proveedor_id]);
CREATE INDEX [FKt2qr9ntss8dw8p9afxrx2qu9q] ON dbo.[stock_lote] ([almacen_id]);
CREATE INDEX [idx_stock_lote_fifo] ON dbo.[stock_lote] ([producto_id], [almacen_id], [fecha_ingreso]);
CREATE INDEX [idx_turnos_usuario_inicio] ON dbo.[turnos_trabajo] ([usuario_id], [inicio_programado]);
CREATE INDEX [idx_turnos_sede_inicio] ON dbo.[turnos_trabajo] ([sede_id], [inicio_programado]);
CREATE UNIQUE INDEX [uk_unidades_codigo] ON dbo.[unidades_medida] ([codigo]);
CREATE INDEX [FKgoecb5d6kdauvtiiw1fjev5lk] ON dbo.[usuario_almacen] ([almacen_id]);
CREATE INDEX [FKi9sqexhbqftvvko3fafgekv6h] ON dbo.[usuario_almacen] ([usuario_id]);
CREATE UNIQUE INDEX [UKm2dvbwfge291euvmk6vkkocao] ON dbo.[usuarios] ([username]);
CREATE UNIQUE INDEX [UKcdmw5hxlfj78uf4997i3qyyw5] ON dbo.[usuarios] ([correo]) WHERE [correo] IS NOT NULL;
CREATE UNIQUE INDEX [UKggd9d47p8x7m0ajavk1ayuyqs] ON dbo.[usuarios] ([dni]) WHERE [dni] IS NOT NULL;
CREATE INDEX [FKqf5elo4jcq7qrt83oi0qmenjo] ON dbo.[usuarios] ([rol_id]);

-- ---------------------------------------------------------------------
--  CLAVES FORANEAS
-- ---------------------------------------------------------------------
ALTER TABLE dbo.[almacenes] WITH CHECK ADD CONSTRAINT [fk_almacenes_sede] FOREIGN KEY ([sede_id]) REFERENCES dbo.[sedes] ([id]);
ALTER TABLE dbo.[areas] WITH CHECK ADD CONSTRAINT [FKi34g1nmbglpq6769gc1na4sql] FOREIGN KEY ([local_id]) REFERENCES dbo.[locales] ([id]);
ALTER TABLE dbo.[caja_movimientos] WITH CHECK ADD CONSTRAINT [fk_caja_mov_turno] FOREIGN KEY ([caja_turno_id]) REFERENCES dbo.[caja_turnos] ([id]);
ALTER TABLE dbo.[caja_movimientos] WITH CHECK ADD CONSTRAINT [fk_caja_mov_usuario] FOREIGN KEY ([usuario_id]) REFERENCES dbo.[usuarios] ([id]);
ALTER TABLE dbo.[caja_turnos] WITH CHECK ADD CONSTRAINT [fk_caja_sede] FOREIGN KEY ([sede_id]) REFERENCES dbo.[sedes] ([id]);
ALTER TABLE dbo.[caja_turnos] WITH CHECK ADD CONSTRAINT [fk_caja_usuario_apertura] FOREIGN KEY ([usuario_apertura_id]) REFERENCES dbo.[usuarios] ([id]);
ALTER TABLE dbo.[caja_turnos] WITH CHECK ADD CONSTRAINT [fk_caja_usuario_cierre] FOREIGN KEY ([usuario_cierre_id]) REFERENCES dbo.[usuarios] ([id]);
ALTER TABLE dbo.[comprobantes] WITH CHECK ADD CONSTRAINT [fk_comprobantes_cliente] FOREIGN KEY ([cliente_id]) REFERENCES dbo.[clientes] ([id]);
ALTER TABLE dbo.[comprobantes] WITH CHECK ADD CONSTRAINT [fk_comprobantes_pedido] FOREIGN KEY ([pedido_id]) REFERENCES dbo.[pedidos] ([id]);
ALTER TABLE dbo.[comprobantes] WITH CHECK ADD CONSTRAINT [fk_comprobantes_serie] FOREIGN KEY ([serie_id]) REFERENCES dbo.[series_comprobante] ([id]);
ALTER TABLE dbo.[consumo_lote] WITH CHECK ADD CONSTRAINT [FK387w1825obo3wbnv7d1p75l1o] FOREIGN KEY ([almacen_id]) REFERENCES dbo.[almacenes] ([id]);
ALTER TABLE dbo.[consumo_lote] WITH CHECK ADD CONSTRAINT [FKfwk3jh67poxtk5xre3jhisbrc] FOREIGN KEY ([producto_id]) REFERENCES dbo.[productos] ([id]);
ALTER TABLE dbo.[consumo_lote] WITH CHECK ADD CONSTRAINT [FKhdnn6d6d7oclebkf4jusbiw54] FOREIGN KEY ([lote_id]) REFERENCES dbo.[stock_lote] ([lote_id]);
ALTER TABLE dbo.[conversiones_unidad] WITH CHECK ADD CONSTRAINT [fk_conversion_destino] FOREIGN KEY ([unidad_destino_id]) REFERENCES dbo.[unidades_medida] ([id]);
ALTER TABLE dbo.[conversiones_unidad] WITH CHECK ADD CONSTRAINT [fk_conversion_origen] FOREIGN KEY ([unidad_origen_id]) REFERENCES dbo.[unidades_medida] ([id]);
ALTER TABLE dbo.[conversiones_unidad] WITH CHECK ADD CONSTRAINT [fk_conversion_producto] FOREIGN KEY ([producto_id]) REFERENCES dbo.[productos] ([id]);
ALTER TABLE dbo.[detalle_merma] WITH CHECK ADD CONSTRAINT [FKkkyp60cdpqbc336uc2bqowmn6] FOREIGN KEY ([merma_id]) REFERENCES dbo.[mermas] ([id]);
ALTER TABLE dbo.[detalle_merma] WITH CHECK ADD CONSTRAINT [FKl2iitkgeb8psbgxdy2ln5scni] FOREIGN KEY ([producto_id]) REFERENCES dbo.[productos] ([id]);
ALTER TABLE dbo.[detalle_merma] WITH CHECK ADD CONSTRAINT [FKnq55xfuhik3p4w7d3i2j93l11] FOREIGN KEY ([motivo_merma_id]) REFERENCES dbo.[motivos_merma] ([id]);
ALTER TABLE dbo.[detalle_movimiento] WITH CHECK ADD CONSTRAINT [FK2s5fpe2sowghv3janv7a1ahr4] FOREIGN KEY ([producto_id]) REFERENCES dbo.[productos] ([id]);
ALTER TABLE dbo.[detalle_movimiento] WITH CHECK ADD CONSTRAINT [FKnf3xt9br738q2o7thd6fjuhc0] FOREIGN KEY ([movimiento_id]) REFERENCES dbo.[movimientos] ([id]);
ALTER TABLE dbo.[detalle_orden_compra] WITH CHECK ADD CONSTRAINT [FK74dm3cxeca26yr4uew367wh5s] FOREIGN KEY ([producto_id]) REFERENCES dbo.[productos] ([id]);
ALTER TABLE dbo.[detalle_orden_compra] WITH CHECK ADD CONSTRAINT [FKhyqogg2gbjqnv946oqkop2dsb] FOREIGN KEY ([orden_compra_id]) REFERENCES dbo.[ordenes_compra] ([id]);
ALTER TABLE dbo.[detalle_salida] WITH CHECK ADD CONSTRAINT [FKjn3nmely7infnkc5pvpeuqqui] FOREIGN KEY ([lote_id]) REFERENCES dbo.[stock_lote] ([lote_id]);
ALTER TABLE dbo.[detalle_salida] WITH CHECK ADD CONSTRAINT [FKlobr2toqx0as6islbw8px3cg7] FOREIGN KEY ([salida_id]) REFERENCES dbo.[salidas] ([id]);
ALTER TABLE dbo.[detalle_salida] WITH CHECK ADD CONSTRAINT [FKn5bd3w3vman29clqlrs7kf1e9] FOREIGN KEY ([producto_id]) REFERENCES dbo.[productos] ([id]);
ALTER TABLE dbo.[locales] WITH CHECK ADD CONSTRAINT [fk_locales_sede] FOREIGN KEY ([sede_id]) REFERENCES dbo.[sedes] ([id]);
ALTER TABLE dbo.[locales] WITH CHECK ADD CONSTRAINT [FKe14n11k9kafkrjcexdh6gr08t] FOREIGN KEY ([almacen_id]) REFERENCES dbo.[almacenes] ([id]);
ALTER TABLE dbo.[mermas] WITH CHECK ADD CONSTRAINT [FK7mr062bj4hxlek7swwjwrd2dw] FOREIGN KEY ([almacen_id]) REFERENCES dbo.[almacenes] ([id]);
ALTER TABLE dbo.[mermas] WITH CHECK ADD CONSTRAINT [FKmyjymnj40r1wnd9883a1ip00e] FOREIGN KEY ([motivo_merma_id]) REFERENCES dbo.[motivos_merma] ([id]);
ALTER TABLE dbo.[mermas] WITH CHECK ADD CONSTRAINT [FKns8xuyalff7s4yb9pmr59f9sy] FOREIGN KEY ([usuario_id]) REFERENCES dbo.[usuarios] ([id]);
ALTER TABLE dbo.[mesas_restaurante] WITH CHECK ADD CONSTRAINT [fk_mesas_sede] FOREIGN KEY ([sede_id]) REFERENCES dbo.[sedes] ([id]);
ALTER TABLE dbo.[movimientos] WITH CHECK ADD CONSTRAINT [FK114r6r1i2sn7g9i8qtou9ui8s] FOREIGN KEY ([producto_id]) REFERENCES dbo.[productos] ([id]);
ALTER TABLE dbo.[movimientos] WITH CHECK ADD CONSTRAINT [FK2ofduyqqwmyyf07vue5g6iv7m] FOREIGN KEY ([usuario_id]) REFERENCES dbo.[usuarios] ([id]);
ALTER TABLE dbo.[movimientos] WITH CHECK ADD CONSTRAINT [FKch9pj3tdwfcqv3ylqpqgk5p7c] FOREIGN KEY ([salida_id]) REFERENCES dbo.[salidas] ([id]);
ALTER TABLE dbo.[movimientos] WITH CHECK ADD CONSTRAINT [FKk6jx9y0sn25tnqkqfngisw8tq] FOREIGN KEY ([almacen_destino_id]) REFERENCES dbo.[almacenes] ([id]);
ALTER TABLE dbo.[movimientos] WITH CHECK ADD CONSTRAINT [FKm2miu08yy320twoqiu99kwpor] FOREIGN KEY ([almacen_id]) REFERENCES dbo.[almacenes] ([id]);
ALTER TABLE dbo.[movimientos] WITH CHECK ADD CONSTRAINT [FKmtxa49ut6sgelx5wj72yuonuu] FOREIGN KEY ([orden_compra_id]) REFERENCES dbo.[ordenes_compra] ([id]);
ALTER TABLE dbo.[movimientos] WITH CHECK ADD CONSTRAINT [FKpw88wsme414ut7m562rkbx0la] FOREIGN KEY ([merma_id]) REFERENCES dbo.[mermas] ([id]);
ALTER TABLE dbo.[notificacion_lectura] WITH CHECK ADD CONSTRAINT [fk_lectura_notificacion] FOREIGN KEY ([notificacion_id]) REFERENCES dbo.[notificaciones] ([id]) ON DELETE CASCADE;
ALTER TABLE dbo.[notificacion_lectura] WITH CHECK ADD CONSTRAINT [fk_lectura_usuario] FOREIGN KEY ([usuario_id]) REFERENCES dbo.[usuarios] ([id]);
ALTER TABLE dbo.[ordenes_compra] WITH CHECK ADD CONSTRAINT [FK9iptd23jc1q24vtern9lkaesy] FOREIGN KEY ([creado_por]) REFERENCES dbo.[usuarios] ([id]);
ALTER TABLE dbo.[ordenes_compra] WITH CHECK ADD CONSTRAINT [fk_ordenes_proveedor] FOREIGN KEY ([proveedor_id]) REFERENCES dbo.[proveedores] ([id]);
ALTER TABLE dbo.[ordenes_compra] WITH CHECK ADD CONSTRAINT [FKcvlwm5flgimm0v419b0sf67hl] FOREIGN KEY ([almacen_id]) REFERENCES dbo.[almacenes] ([id]);
ALTER TABLE dbo.[pagos] WITH CHECK ADD CONSTRAINT [fk_pagos_caja] FOREIGN KEY ([caja_turno_id]) REFERENCES dbo.[caja_turnos] ([id]);
ALTER TABLE dbo.[pagos] WITH CHECK ADD CONSTRAINT [fk_pagos_pedido] FOREIGN KEY ([pedido_id]) REFERENCES dbo.[pedidos] ([id]);
ALTER TABLE dbo.[pagos] WITH CHECK ADD CONSTRAINT [fk_pagos_usuario] FOREIGN KEY ([usuario_id]) REFERENCES dbo.[usuarios] ([id]);
ALTER TABLE dbo.[pedido_detalle] WITH CHECK ADD CONSTRAINT [fk_detalle_carta] FOREIGN KEY ([carta_id]) REFERENCES dbo.[carta] ([carta_id]);
ALTER TABLE dbo.[pedido_detalle] WITH CHECK ADD CONSTRAINT [fk_detalle_pedido] FOREIGN KEY ([pedido_id]) REFERENCES dbo.[pedidos] ([id]);
ALTER TABLE dbo.[pedidos] WITH CHECK ADD CONSTRAINT [fk_pedidos_cliente] FOREIGN KEY ([cliente_id]) REFERENCES dbo.[clientes] ([id]);
ALTER TABLE dbo.[pedidos] WITH CHECK ADD CONSTRAINT [fk_pedidos_mesa] FOREIGN KEY ([mesa_id]) REFERENCES dbo.[mesas_restaurante] ([id]);
ALTER TABLE dbo.[pedidos] WITH CHECK ADD CONSTRAINT [fk_pedidos_mozo] FOREIGN KEY ([mozo_id]) REFERENCES dbo.[usuarios] ([id]);
ALTER TABLE dbo.[pedidos] WITH CHECK ADD CONSTRAINT [fk_pedidos_sede] FOREIGN KEY ([sede_id]) REFERENCES dbo.[sedes] ([id]);
ALTER TABLE dbo.[producto_precio_historial] WITH CHECK ADD CONSTRAINT [fk_precio_historial_producto] FOREIGN KEY ([producto_id]) REFERENCES dbo.[productos] ([id]);
ALTER TABLE dbo.[productos] WITH CHECK ADD CONSTRAINT [FK2fwq10nwymfv7fumctxt9vpgb] FOREIGN KEY ([categoria_id]) REFERENCES dbo.[categorias] ([id]);
ALTER TABLE dbo.[productos] WITH CHECK ADD CONSTRAINT [fk_productos_unidad] FOREIGN KEY ([unidad_medida_id]) REFERENCES dbo.[unidades_medida] ([id]);
ALTER TABLE dbo.[proveedor_producto] WITH CHECK ADD CONSTRAINT [fk_prov_prod_producto] FOREIGN KEY ([producto_id]) REFERENCES dbo.[productos] ([id]);
ALTER TABLE dbo.[proveedor_producto] WITH CHECK ADD CONSTRAINT [fk_prov_prod_proveedor] FOREIGN KEY ([proveedor_id]) REFERENCES dbo.[proveedores] ([id]);
ALTER TABLE dbo.[receta_detalle] WITH CHECK ADD CONSTRAINT [fk_receta_det_producto] FOREIGN KEY ([producto_id]) REFERENCES dbo.[productos] ([id]);
ALTER TABLE dbo.[receta_detalle] WITH CHECK ADD CONSTRAINT [fk_receta_det_receta] FOREIGN KEY ([receta_id]) REFERENCES dbo.[recetas] ([id]) ON DELETE CASCADE;
ALTER TABLE dbo.[receta_detalle] WITH CHECK ADD CONSTRAINT [fk_receta_det_unidad] FOREIGN KEY ([unidad_medida_id]) REFERENCES dbo.[unidades_medida] ([id]);
ALTER TABLE dbo.[recetas] WITH CHECK ADD CONSTRAINT [fk_recetas_carta] FOREIGN KEY ([carta_id]) REFERENCES dbo.[carta] ([carta_id]);
ALTER TABLE dbo.[reservas] WITH CHECK ADD CONSTRAINT [fk_reservas_cliente] FOREIGN KEY ([cliente_id]) REFERENCES dbo.[clientes] ([id]);
ALTER TABLE dbo.[reservas] WITH CHECK ADD CONSTRAINT [fk_reservas_mesa] FOREIGN KEY ([mesa_id]) REFERENCES dbo.[mesas_restaurante] ([id]);
ALTER TABLE dbo.[reservas] WITH CHECK ADD CONSTRAINT [fk_reservas_sede] FOREIGN KEY ([sede_id]) REFERENCES dbo.[sedes] ([id]);
ALTER TABLE dbo.[rol_permiso] WITH CHECK ADD CONSTRAINT [FK1cuj3yod3ci90fds9hv6dfed7] FOREIGN KEY ([permiso_id]) REFERENCES dbo.[permisos] ([id]);
ALTER TABLE dbo.[rol_permiso] WITH CHECK ADD CONSTRAINT [FKsfps2dfuosroh7vg5bihe13y1] FOREIGN KEY ([rol_id]) REFERENCES dbo.[roles] ([id]);
ALTER TABLE dbo.[salidas] WITH CHECK ADD CONSTRAINT [FK5cks8axufty2wc92189g6yxv] FOREIGN KEY ([almacen_id]) REFERENCES dbo.[almacenes] ([id]);
ALTER TABLE dbo.[salidas] WITH CHECK ADD CONSTRAINT [FKdmonpwpoofqmdrwpfhtxihgdd] FOREIGN KEY ([usuario_id]) REFERENCES dbo.[usuarios] ([id]);
ALTER TABLE dbo.[salidas] WITH CHECK ADD CONSTRAINT [FKivv82357g9yopx9p7o7r7sbw] FOREIGN KEY ([almacen_destino_id]) REFERENCES dbo.[almacenes] ([id]);
ALTER TABLE dbo.[salidas] WITH CHECK ADD CONSTRAINT [FKsmdh1cwywcuqmf6ajne1h156e] FOREIGN KEY ([local_id]) REFERENCES dbo.[locales] ([id]);
ALTER TABLE dbo.[sedes] WITH CHECK ADD CONSTRAINT [fk_sedes_empresa] FOREIGN KEY ([empresa_id]) REFERENCES dbo.[empresa] ([id]);
ALTER TABLE dbo.[series_comprobante] WITH CHECK ADD CONSTRAINT [fk_series_sede] FOREIGN KEY ([sede_id]) REFERENCES dbo.[sedes] ([id]);
ALTER TABLE dbo.[sesiones_usuario] WITH CHECK ADD CONSTRAINT [fk_sesiones_usuario] FOREIGN KEY ([usuario_id]) REFERENCES dbo.[usuarios] ([id]);
ALTER TABLE dbo.[stock] WITH CHECK ADD CONSTRAINT [FK3nvhey6kf4r07rcmg8cdshr1u] FOREIGN KEY ([almacen_id]) REFERENCES dbo.[almacenes] ([id]);
ALTER TABLE dbo.[stock] WITH CHECK ADD CONSTRAINT [FKniulcqv2swrxamph72kfnb1mv] FOREIGN KEY ([proveedor_id]) REFERENCES dbo.[proveedores] ([id]);
ALTER TABLE dbo.[stock] WITH CHECK ADD CONSTRAINT [FKp1b1f0ghvhgcwe4xyvjghectj] FOREIGN KEY ([producto_id]) REFERENCES dbo.[productos] ([id]);
ALTER TABLE dbo.[stock_lote] WITH CHECK ADD CONSTRAINT [FK9d8sk0o91trw0wo60uh1gpowf] FOREIGN KEY ([producto_id]) REFERENCES dbo.[productos] ([id]);
ALTER TABLE dbo.[stock_lote] WITH CHECK ADD CONSTRAINT [FKt2qr9ntss8dw8p9afxrx2qu9q] FOREIGN KEY ([almacen_id]) REFERENCES dbo.[almacenes] ([id]);
ALTER TABLE dbo.[turnos_trabajo] WITH CHECK ADD CONSTRAINT [fk_turnos_sede] FOREIGN KEY ([sede_id]) REFERENCES dbo.[sedes] ([id]);
ALTER TABLE dbo.[turnos_trabajo] WITH CHECK ADD CONSTRAINT [fk_turnos_usuario] FOREIGN KEY ([usuario_id]) REFERENCES dbo.[usuarios] ([id]);
ALTER TABLE dbo.[usuario_almacen] WITH CHECK ADD CONSTRAINT [FKgoecb5d6kdauvtiiw1fjev5lk] FOREIGN KEY ([almacen_id]) REFERENCES dbo.[almacenes] ([id]);
ALTER TABLE dbo.[usuario_almacen] WITH CHECK ADD CONSTRAINT [FKi9sqexhbqftvvko3fafgekv6h] FOREIGN KEY ([usuario_id]) REFERENCES dbo.[usuarios] ([id]);
ALTER TABLE dbo.[usuarios] WITH CHECK ADD CONSTRAINT [FKqf5elo4jcq7qrt83oi0qmenjo] FOREIGN KEY ([rol_id]) REFERENCES dbo.[roles] ([id]);


-- =====================================================================
--  DATOS INICIALES
--  Catalogos que el sistema necesita para funcionar desde el primer dia.
--  Los usuarios y roles se crean desde la aplicacion.
-- =====================================================================

-- Empresa y sede principal -------------------------------------------
SET IDENTITY_INSERT dbo.[empresa] ON;
INSERT INTO dbo.[empresa] ([id], [razon_social], [nombre_comercial], [moneda], [fecha_creacion])
VALUES (1, N'Loloyta', N'Loloyta', N'PEN', SYSDATETIME());
SET IDENTITY_INSERT dbo.[empresa] OFF;

SET IDENTITY_INSERT dbo.[sedes] ON;
INSERT INTO dbo.[sedes] ([id], [empresa_id], [nombre], [activo], [fecha_creacion])
VALUES (1, 1, N'Sede Principal', 1, SYSDATETIME());
SET IDENTITY_INSERT dbo.[sedes] OFF;

-- Parametros del sistema ----------------------------------------------
INSERT INTO dbo.[configuracion] ([clave], [valor], [tipo], [grupo], [descripcion], [fecha_creacion]) VALUES
(N'general.igv_porcentaje',             N'18',     N'NUMERO',   N'GENERAL',      N'Porcentaje de IGV aplicado a los comprobantes', SYSDATETIME()),
(N'general.sede_principal_id',          N'1',      N'NUMERO',   N'GENERAL',      N'Sede asignada por defecto a los registros nuevos', SYSDATETIME()),
(N'kds.minutos_alerta',                 N'15',     N'NUMERO',   N'COCINA',       N'Minutos de espera para pintar un pedido en amarillo', SYSDATETIME()),
(N'kds.minutos_critico',                N'30',     N'NUMERO',   N'COCINA',       N'Minutos de espera para pintar un pedido en rojo', SYSDATETIME()),
(N'inventario.descontar_por_receta',    N'false',  N'BOOLEANO', N'INVENTARIO',   N'Al cobrar un pedido, descontar del almacen los insumos de cada receta', SYSDATETIME()),
(N'inventario.almacen_restaurante_id',  N'',       N'NUMERO',   N'INVENTARIO',   N'Almacen del que se descuentan los insumos de las recetas', SYSDATETIME()),
(N'inventario.dias_alerta_vencimiento', N'7',      N'NUMERO',   N'INVENTARIO',   N'Dias de anticipacion para avisar lotes por vencer', SYSDATETIME()),
(N'caja.requerir_turno_abierto',        N'false',  N'BOOLEANO', N'CAJA',         N'Exigir un turno de caja abierto para poder cobrar', SYSDATETIME()),
(N'seguridad.max_intentos_login',       N'5',      N'NUMERO',   N'SEGURIDAD',    N'Intentos fallidos antes de bloquear la cuenta', SYSDATETIME()),
(N'seguridad.minutos_bloqueo',          N'15',     N'NUMERO',   N'SEGURIDAD',    N'Minutos que la cuenta permanece bloqueada', SYSDATETIME()),
(N'comprobantes.tipo_por_defecto',      N'TICKET', N'TEXTO',    N'COMPROBANTES', N'Comprobante sugerido al cobrar: TICKET, BOLETA o FACTURA', SYSDATETIME());

-- Unidades de medida y conversiones -----------------------------------
INSERT INTO dbo.[unidades_medida] ([codigo], [nombre], [tipo], [fecha_creacion]) VALUES
(N'KG',      N'Kilogramo', N'MASA',    SYSDATETIME()),
(N'G',       N'Gramo',     N'MASA',    SYSDATETIME()),
(N'LTS',     N'Litro',     N'VOLUMEN', SYSDATETIME()),
(N'ML',      N'Mililitro', N'VOLUMEN', SYSDATETIME()),
(N'UND',     N'Unidad',    N'UNIDAD',  SYSDATETIME()),
(N'PORC',    N'Porcion',   N'UNIDAD',  SYSDATETIME()),
(N'BOTELLA', N'Botella',   N'UNIDAD',  SYSDATETIME()),
(N'CAJA',    N'Caja',      N'UNIDAD',  SYSDATETIME()),
(N'PAQ',     N'Paquete',   N'UNIDAD',  SYSDATETIME());

INSERT INTO dbo.[conversiones_unidad] ([unidad_origen_id], [unidad_destino_id], [factor], [fecha_creacion])
SELECT o.id, d.id, 1000, SYSDATETIME()
FROM dbo.[unidades_medida] o CROSS JOIN dbo.[unidades_medida] d
WHERE (o.codigo = N'KG' AND d.codigo = N'G') OR (o.codigo = N'LTS' AND d.codigo = N'ML');

-- Punto de venta: cliente generico y series de comprobantes -----------
SET IDENTITY_INSERT dbo.[clientes] ON;
INSERT INTO dbo.[clientes] ([id], [tipo_documento], [numero_documento], [nombre], [fecha_creacion])
VALUES (1, N'SIN_DOCUMENTO', NULL, N'CLIENTES VARIOS', SYSDATETIME());
SET IDENTITY_INSERT dbo.[clientes] OFF;

INSERT INTO dbo.[series_comprobante] ([sede_id], [tipo], [serie], [fecha_creacion]) VALUES
(1, N'TICKET',  N'T001', SYSDATETIME()),
(1, N'BOLETA',  N'B001', SYSDATETIME()),
(1, N'FACTURA', N'F001', SYSDATETIME());

-- Permisos del sistema ------------------------------------------------
INSERT INTO dbo.[permisos] ([accion], [activo], [codigo], [descripcion], [modulo], [fecha_creacion]) VALUES
(N'VER', 1, N'PRODUCTOS_VER',       N'Visualizar catálogo de productos',                     N'Productos',          SYSDATETIME()),
(N'VER', 1, N'ORDENES_VER',         N'Visualizar órdenes de ingreso',                        N'Ordenes',            SYSDATETIME()),
(N'VER', 1, N'SALIDAS_VER',         N'Visualizar salidas de almacén',                        N'Salidas',            SYSDATETIME()),
(N'VER', 1, N'MERMAS_VER',          N'Visualizar control de mermas',                         N'Mermas',             SYSDATETIME()),
(N'VER', 1, N'PROVEEDORES_VER',     N'Visualizar lista de proveedores',                      N'Proveedores',        SYSDATETIME()),
(N'VER', 1, N'STOCK_VER',           N'Visualizar niveles de inventario',                     N'Stock',              SYSDATETIME()),
(N'VER', 1, N'MOVIMIENTOS_VER',     N'Visualizar historial de movimientos',                  N'Movimientos',        SYSDATETIME()),
(N'VER', 1, N'ALMACENES_VER',       N'Visualizar almacenes',                                 N'Almacenes',          SYSDATETIME()),
(N'VER', 1, N'LOCALES_VER',         N'Visualizar locales',                                   N'Locales',            SYSDATETIME()),
(N'VER', 1, N'USUARIOS_VER',        N'Gestionar usuarios del sistema',                       N'Usuarios',           SYSDATETIME()),
(N'VER', 1, N'ROLES_VER',           N'Gestionar roles y accesos',                            N'Roles',              SYSDATETIME()),
(N'VER', 1, N'COCINA_VER',          N'Visualizar y gestionar pedidos en el panel de cocina', N'Cocina',             SYSDATETIME()),
(N'VER', 1, N'MESAS_VER',           N'Atender mesas y tomar pedidos del restaurante',        N'Mesas',              SYSDATETIME()),
(N'VER', 1, N'CARTA_VER',           N'Gestionar la carta, menú y diseño del plano',          N'Restaurante Admin',  SYSDATETIME()),
(N'VER', 1, N'VENTAS_VER',          N'Visualizar el reporte de ventas del restaurante',      N'Ventas Restaurante', SYSDATETIME()),
(N'VER', 1, N'CAJA_VER',            N'Abrir, operar y cerrar caja; cobrar pedidos',          N'Caja',               SYSDATETIME()),
(N'VER', 1, N'CLIENTES_VER',        N'Gestionar clientes',                                   N'Clientes',           SYSDATETIME()),
(N'VER', 1, N'RESERVAS_VER',        N'Gestionar reservas de mesas',                          N'Reservas',           SYSDATETIME()),
(N'VER', 1, N'TURNOS_VER',          N'Programar turnos y registrar asistencia',              N'Personal',           SYSDATETIME()),
(N'VER', 1, N'UNIDADES_VER',        N'Gestionar unidades de medida y conversiones',          N'Inventario',         SYSDATETIME()),
(N'VER', 1, N'CONFIGURACION_VER',   N'Configurar empresa, sedes, series y parametros',       N'Sistema',            SYSDATETIME()),
(N'VER', 1, N'AUDITORIA_VER',       N'Consultar la auditoria de cambios',                    N'Sistema',            SYSDATETIME()),
(N'VER', 1, N'SESIONES_VER',        N'Ver y cerrar sesiones activas',                        N'Sistema',            SYSDATETIME()),
(N'VER', 1, N'REPORTES_VER',          N'Acceder al centro de reportes',                        N'Reportes',           SYSDATETIME()),
(N'VER', 1, N'GASTOSPRODUCTOS_VER',   N'Ver el reporte de gastos por producto',                N'Reportes',           SYSDATETIME()),
(N'VER', 1, N'GASTOSPROVEEDORES_VER', N'Ver el reporte de gastos por proveedor',             N'Reportes',           SYSDATETIME()),
(N'VER', 1, N'DASHBOARD_VER',         N'Ver el panel de inicio',                               N'Inicio',             SYSDATETIME());
