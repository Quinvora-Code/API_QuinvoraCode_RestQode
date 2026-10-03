-- =====================================================================
--  Sistema Loloyta - Procedimientos almacenados (SQL Server)
-- ---------------------------------------------------------------------
--  Migracion REPETIBLE de Flyway: se vuelve a aplicar automaticamente
--  cada vez que cambia el contenido de este archivo, asi los SP de todos
--  los entornos quedan siempre iguales al codigo. No hace falta
--  ejecutarlo a mano. Cada procedimiento va en su propio lote (GO).
--
--  Convencion: cada SP de listado recibe @p_limit / @p_offset y devuelve,
--  ademas de las columnas del listado, la columna total_registros con el
--  total de filas que cumplen el filtro. Asi una sola llamada resuelve la
--  pagina y el conteo.
--
--  Los filtros opcionales ("todos" = NULL, '' o 0) usan OPTION (RECOMPILE)
--  para que SQL Server arme el plan con los valores reales de cada llamada.
-- =====================================================================

-- ---------------------------------------------------------------------
-- Catalogo de Productos
-- ---------------------------------------------------------------------
CREATE OR ALTER PROCEDURE dbo.sp_productos_paginado
    @p_busqueda NVARCHAR(180),
    @p_limit    INT,
    @p_offset   INT
AS
BEGIN
    SET NOCOUNT ON;
    DECLARE @v_busqueda NVARCHAR(190) = CONCAT(N'%', ISNULL(@p_busqueda, N''), N'%');

    SELECT
        p.id                                AS id,
        p.nombre                            AS nombre,
        p.descripcion                       AS descripcion,
        p.unidad_medida                     AS unidad_medida,
        p.precio_actual                     AS precio_actual,
        p.stock_minimo                      AS stock_minimo,
        p.activo                            AS activo,
        p.fecha_creacion                    AS fecha_creacion,
        c.id                                AS categoria_id,
        c.nombre                            AS categoria_nombre,
        COUNT(*) OVER ()                    AS total_registros
    FROM dbo.productos p
    LEFT JOIN dbo.categorias c ON c.id = p.categoria_id
    WHERE ISNULL(@p_busqueda, N'') = N''
       OR p.nombre        LIKE @v_busqueda
       OR p.descripcion   LIKE @v_busqueda
       OR p.unidad_medida LIKE @v_busqueda
       OR c.nombre        LIKE @v_busqueda
    ORDER BY p.id DESC
    OFFSET @p_offset ROWS FETCH NEXT @p_limit ROWS ONLY
    OPTION (RECOMPILE);
END
GO

-- ---------------------------------------------------------------------
-- Menu y Carta
-- ---------------------------------------------------------------------
CREATE OR ALTER PROCEDURE dbo.sp_carta_paginado
    @p_busqueda NVARCHAR(180),
    @p_tipo     NVARCHAR(20),
    @p_limit    INT,
    @p_offset   INT
AS
BEGIN
    SET NOCOUNT ON;
    DECLARE @v_busqueda NVARCHAR(190) = CONCAT(N'%', ISNULL(@p_busqueda, N''), N'%');

    SELECT
        k.carta_id                          AS id,
        k.nombre                            AS nombre,
        k.tipo                              AS tipo,
        k.precio                            AS precio,
        k.disponible                        AS disponible,
        COUNT(*) OVER ()                    AS total_registros
    FROM dbo.carta k
    WHERE (ISNULL(@p_busqueda, N'') = N'' OR k.nombre LIKE @v_busqueda)
      AND (ISNULL(@p_tipo, N'') = N''     OR k.tipo = @p_tipo)
    ORDER BY k.carta_id DESC
    OFFSET @p_offset ROWS FETCH NEXT @p_limit ROWS ONLY
    OPTION (RECOMPILE);
END
GO

-- ---------------------------------------------------------------------
-- Inventario Actual (stock por almacen)
-- ---------------------------------------------------------------------
CREATE OR ALTER PROCEDURE dbo.sp_stock_paginado
    @p_busqueda   NVARCHAR(180),
    @p_almacen_id BIGINT,
    @p_limit      INT,
    @p_offset     INT
AS
BEGIN
    SET NOCOUNT ON;
    DECLARE @v_busqueda NVARCHAR(190) = CONCAT(N'%', ISNULL(@p_busqueda, N''), N'%');

    SELECT
        s.id                                AS id,
        p.id                                AS producto_id,
        p.nombre                            AS producto_nombre,
        p.descripcion                       AS producto_descripcion,
        p.unidad_medida                     AS unidad_medida,
        p.stock_minimo                      AS stock_minimo,
        a.id                                AS almacen_id,
        a.nombre                            AS almacen_nombre,
        pr.id                               AS proveedor_id,
        pr.nombre                           AS proveedor_nombre,
        s.cantidad                          AS cantidad,
        s.ultima_actualizacion              AS ultima_actualizacion,
        s.stock_minimo                      AS politica_minimo,
        s.stock_maximo                      AS politica_maximo,
        s.dias_cobertura                    AS dias_cobertura,
        s.politica_automatica               AS politica_automatica,
        COUNT(*) OVER ()                    AS total_registros
    FROM dbo.stock s
    INNER JOIN dbo.productos   p  ON p.id  = s.producto_id
    INNER JOIN dbo.almacenes   a  ON a.id  = s.almacen_id
    LEFT  JOIN dbo.proveedores pr ON pr.id = s.proveedor_id
    WHERE (@p_almacen_id IS NULL OR @p_almacen_id = 0 OR a.id = @p_almacen_id)
      AND (ISNULL(@p_busqueda, N'') = N''
           OR p.nombre      LIKE @v_busqueda
           OR p.descripcion LIKE @v_busqueda
           OR a.nombre      LIKE @v_busqueda
           OR pr.nombre     LIKE @v_busqueda)
    ORDER BY a.nombre ASC, p.nombre ASC
    OFFSET @p_offset ROWS FETCH NEXT @p_limit ROWS ONLY
    OPTION (RECOMPILE);
END
GO

-- ---------------------------------------------------------------------
-- Auditoria de Stock: todos los productos activos, marcando cuales ya
-- estan asignados al almacen auditado.
-- ---------------------------------------------------------------------
CREATE OR ALTER PROCEDURE dbo.sp_stock_auditoria_paginado
    @p_almacen_id    BIGINT,
    @p_busqueda      NVARCHAR(180),
    @p_proveedor_id  BIGINT,
    @p_sin_proveedor BIT,
    @p_limit         INT,
    @p_offset        INT
AS
BEGIN
    SET NOCOUNT ON;
    DECLARE @v_busqueda NVARCHAR(190) = CONCAT(N'%', ISNULL(@p_busqueda, N''), N'%');

    SELECT
        p.id                                AS producto_id,
        p.nombre                            AS producto_nombre,
        p.descripcion                       AS producto_descripcion,
        p.unidad_medida                     AS unidad_medida,
        c.nombre                            AS categoria_nombre,
        s.id                                AS stock_id,
        CAST(CASE WHEN s.id IS NOT NULL THEN 1 ELSE 0 END AS BIT) AS asignado,
        s.cantidad                          AS cantidad,
        pr.id                               AS proveedor_id,
        pr.nombre                           AS proveedor_nombre,
        COUNT(*) OVER ()                    AS total_registros
    FROM dbo.productos p
    LEFT JOIN dbo.categorias  c  ON c.id  = p.categoria_id
    LEFT JOIN dbo.stock       s  ON s.producto_id = p.id AND s.almacen_id = @p_almacen_id
    LEFT JOIN dbo.proveedores pr ON pr.id = s.proveedor_id
    WHERE p.activo = 1
      AND (ISNULL(@p_busqueda, N'') = N''
           OR p.nombre      LIKE @v_busqueda
           OR p.descripcion LIKE @v_busqueda
           OR c.nombre      LIKE @v_busqueda)
      AND (
            @p_sin_proveedor = 0
            AND (@p_proveedor_id IS NULL OR @p_proveedor_id = 0 OR pr.id = @p_proveedor_id)
          OR
            @p_sin_proveedor = 1
            AND pr.id IS NULL
          )
    ORDER BY p.nombre ASC
    OFFSET @p_offset ROWS FETCH NEXT @p_limit ROWS ONLY
    OPTION (RECOMPILE);
END
GO

-- ---------------------------------------------------------------------
-- Locales Destino
-- ---------------------------------------------------------------------
CREATE OR ALTER PROCEDURE dbo.sp_locales_paginado
    @p_busqueda NVARCHAR(180),
    @p_limit    INT,
    @p_offset   INT
AS
BEGIN
    SET NOCOUNT ON;
    DECLARE @v_busqueda NVARCHAR(190) = CONCAT(N'%', ISNULL(@p_busqueda, N''), N'%');

    SELECT
        l.id                                AS id,
        l.nombre                            AS nombre,
        l.ubicacion                         AS ubicacion,
        l.activo                            AS activo,
        l.tiene_areas                       AS tiene_areas,
        l.fecha_creacion                    AS fecha_creacion,
        a.id                                AS almacen_id,
        a.nombre                            AS almacen_nombre,
        (SELECT COUNT(*) FROM dbo.areas ar WHERE ar.local_id = l.id) AS total_areas,
        COUNT(*) OVER ()                    AS total_registros
    FROM dbo.locales l
    LEFT JOIN dbo.almacenes a ON a.id = l.almacen_id
    WHERE ISNULL(@p_busqueda, N'') = N''
       OR l.nombre    LIKE @v_busqueda
       OR l.ubicacion LIKE @v_busqueda
       OR a.nombre    LIKE @v_busqueda
    ORDER BY l.id DESC
    OFFSET @p_offset ROWS FETCH NEXT @p_limit ROWS ONLY
    OPTION (RECOMPILE);
END
GO

-- ---------------------------------------------------------------------
-- Proveedores
-- ---------------------------------------------------------------------
CREATE OR ALTER PROCEDURE dbo.sp_proveedores_paginado
    @p_busqueda NVARCHAR(180),
    @p_limit    INT,
    @p_offset   INT
AS
BEGIN
    SET NOCOUNT ON;
    DECLARE @v_busqueda NVARCHAR(190) = CONCAT(N'%', ISNULL(@p_busqueda, N''), N'%');

    SELECT
        pr.id                               AS id,
        pr.nombre                           AS nombre,
        pr.ruc                              AS ruc,
        pr.telefono                         AS telefono,
        pr.correo                           AS correo,
        pr.direccion                        AS direccion,
        pr.estado_sunat                     AS estado_sunat,
        pr.condicion_sunat                  AS condicion_sunat,
        pr.activo                           AS activo,
        pr.fecha_creacion                   AS fecha_creacion,
        COUNT(*) OVER ()                    AS total_registros
    FROM dbo.proveedores pr
    WHERE ISNULL(@p_busqueda, N'') = N''
       OR pr.nombre   LIKE @v_busqueda
       OR pr.ruc      LIKE @v_busqueda
       OR pr.correo   LIKE @v_busqueda
       OR pr.telefono LIKE @v_busqueda
    ORDER BY pr.id DESC
    OFFSET @p_offset ROWS FETCH NEXT @p_limit ROWS ONLY
    OPTION (RECOMPILE);
END
GO

-- ---------------------------------------------------------------------
-- Usuarios
-- ---------------------------------------------------------------------
CREATE OR ALTER PROCEDURE dbo.sp_usuarios_paginado
    @p_busqueda NVARCHAR(180),
    @p_limit    INT,
    @p_offset   INT
AS
BEGIN
    SET NOCOUNT ON;
    DECLARE @v_busqueda NVARCHAR(190) = CONCAT(N'%', ISNULL(@p_busqueda, N''), N'%');

    SELECT
        u.id                                AS id,
        u.nombre                            AS nombre,
        u.apellido                          AS apellido,
        u.username                          AS username,
        u.correo                            AS correo,
        u.dni                               AS dni,
        u.telefono                          AS telefono,
        u.activo                            AS activo,
        u.puede_salida_entre_almacenes      AS puede_salida_entre_almacenes,
        u.fecha_creacion                    AS fecha_creacion,
        u.ultimo_acceso                     AS ultimo_acceso,
        r.id                                AS rol_id,
        r.nombre                            AS rol_nombre,
        COUNT(*) OVER ()                    AS total_registros
    FROM dbo.usuarios u
    LEFT JOIN dbo.roles r ON r.id = u.rol_id
    WHERE ISNULL(@p_busqueda, N'') = N''
       OR u.nombre   LIKE @v_busqueda
       OR u.apellido LIKE @v_busqueda
       OR u.username LIKE @v_busqueda
       OR u.correo   LIKE @v_busqueda
       OR u.dni      LIKE @v_busqueda
       OR r.nombre   LIKE @v_busqueda
    ORDER BY u.id DESC
    OFFSET @p_offset ROWS FETCH NEXT @p_limit ROWS ONLY
    OPTION (RECOMPILE);
END
GO

-- ---------------------------------------------------------------------
-- Ventas del Restaurante: listado paginado de platillos cobrados
-- Lee de las cuentas cerradas (pedidos + pedido_detalle).
-- ---------------------------------------------------------------------
CREATE OR ALTER PROCEDURE dbo.sp_ventas_paginado
    @p_desde    DATETIME2(6),
    @p_hasta    DATETIME2(6),
    @p_busqueda NVARCHAR(180),
    @p_mesa     INT,
    @p_limit    INT,
    @p_offset   INT
AS
BEGIN
    SET NOCOUNT ON;
    DECLARE @v_busqueda NVARCHAR(190) = CONCAT(N'%', ISNULL(@p_busqueda, N''), N'%');

    SELECT
        d.id                                AS id,
        p.id                                AS pedido_id,
        d.nombre                            AS nombre,
        d.nota                              AS detalle,
        d.cantidad                          AS cantidad,
        d.subtotal                          AS precio,
        m.numero                            AS numero_mesa,
        p.fecha_cierre                      AS fecha,
        COUNT(*) OVER ()                    AS total_registros
    FROM dbo.pedido_detalle d
    INNER JOIN dbo.pedidos p           ON p.id = d.pedido_id
    LEFT  JOIN dbo.mesas_restaurante m ON m.id = p.mesa_id
    WHERE p.estado = N'CERRADO'
      AND d.anulado = 0
      AND (@p_desde IS NULL OR p.fecha_cierre >= @p_desde)
      AND (@p_hasta IS NULL OR p.fecha_cierre <= @p_hasta)
      AND (@p_mesa  IS NULL OR @p_mesa = 0 OR m.numero = @p_mesa)
      AND (ISNULL(@p_busqueda, N'') = N''
           OR d.nombre LIKE @v_busqueda
           OR d.nota   LIKE @v_busqueda)
    ORDER BY p.fecha_cierre DESC, d.id DESC
    OFFSET @p_offset ROWS FETCH NEXT @p_limit ROWS ONLY
    OPTION (RECOMPILE);
END
GO

-- ---------------------------------------------------------------------
-- Ventas del Restaurante: indicadores del periodo filtrado
-- ticket_promedio = venta promedio por cuenta cobrada
-- ---------------------------------------------------------------------
CREATE OR ALTER PROCEDURE dbo.sp_ventas_resumen
    @p_desde    DATETIME2(6),
    @p_hasta    DATETIME2(6),
    @p_busqueda NVARCHAR(180),
    @p_mesa     INT
AS
BEGIN
    SET NOCOUNT ON;
    DECLARE @v_busqueda NVARCHAR(190) = CONCAT(N'%', ISNULL(@p_busqueda, N''), N'%');

    SELECT
        COUNT(DISTINCT p.id)                                         AS cuentas,
        ISNULL(SUM(d.cantidad), 0)                                   AS total_items,
        ISNULL(SUM(d.subtotal), 0)                                   AS total_vendido,
        ISNULL(SUM(d.subtotal) / NULLIF(COUNT(DISTINCT p.id), 0), 0) AS ticket_promedio,
        COUNT(DISTINCT p.mesa_id)                                    AS mesas_atendidas,
        COUNT(DISTINCT CAST(p.fecha_cierre AS DATE))                 AS dias_con_ventas,
        MIN(p.fecha_cierre)                                          AS primera_venta,
        MAX(p.fecha_cierre)                                          AS ultima_venta
    FROM dbo.pedido_detalle d
    INNER JOIN dbo.pedidos p           ON p.id = d.pedido_id
    LEFT  JOIN dbo.mesas_restaurante m ON m.id = p.mesa_id
    WHERE p.estado = N'CERRADO'
      AND d.anulado = 0
      AND (@p_desde IS NULL OR p.fecha_cierre >= @p_desde)
      AND (@p_hasta IS NULL OR p.fecha_cierre <= @p_hasta)
      AND (@p_mesa  IS NULL OR @p_mesa = 0 OR m.numero = @p_mesa)
      AND (ISNULL(@p_busqueda, N'') = N''
           OR d.nombre LIKE @v_busqueda
           OR d.nota   LIKE @v_busqueda)
    OPTION (RECOMPILE);
END
GO

-- ---------------------------------------------------------------------
-- Ventas del Restaurante: serie diaria para el grafico
-- ---------------------------------------------------------------------
CREATE OR ALTER PROCEDURE dbo.sp_ventas_por_dia
    @p_desde    DATETIME2(6),
    @p_hasta    DATETIME2(6),
    @p_busqueda NVARCHAR(180),
    @p_mesa     INT
AS
BEGIN
    SET NOCOUNT ON;
    DECLARE @v_busqueda NVARCHAR(190) = CONCAT(N'%', ISNULL(@p_busqueda, N''), N'%');

    SELECT
        CAST(p.fecha_cierre AS DATE)         AS dia,
        ISNULL(SUM(d.cantidad), 0)           AS items,
        ISNULL(SUM(d.subtotal), 0)           AS total
    FROM dbo.pedido_detalle d
    INNER JOIN dbo.pedidos p           ON p.id = d.pedido_id
    LEFT  JOIN dbo.mesas_restaurante m ON m.id = p.mesa_id
    WHERE p.estado = N'CERRADO'
      AND d.anulado = 0
      AND (@p_desde IS NULL OR p.fecha_cierre >= @p_desde)
      AND (@p_hasta IS NULL OR p.fecha_cierre <= @p_hasta)
      AND (@p_mesa  IS NULL OR @p_mesa = 0 OR m.numero = @p_mesa)
      AND (ISNULL(@p_busqueda, N'') = N''
           OR d.nombre LIKE @v_busqueda
           OR d.nota   LIKE @v_busqueda)
    GROUP BY CAST(p.fecha_cierre AS DATE)
    ORDER BY dia ASC
    OPTION (RECOMPILE);
END
GO

-- ---------------------------------------------------------------------
-- Ventas del Restaurante: ranking de platillos
-- ---------------------------------------------------------------------
CREATE OR ALTER PROCEDURE dbo.sp_ventas_top_productos
    @p_desde  DATETIME2(6),
    @p_hasta  DATETIME2(6),
    @p_mesa   INT,
    @p_limite INT
AS
BEGIN
    SET NOCOUNT ON;

    SELECT TOP (@p_limite)
        d.nombre                             AS nombre,
        ISNULL(SUM(d.cantidad), 0)           AS cantidad,
        ISNULL(SUM(d.subtotal), 0)           AS total
    FROM dbo.pedido_detalle d
    INNER JOIN dbo.pedidos p           ON p.id = d.pedido_id
    LEFT  JOIN dbo.mesas_restaurante m ON m.id = p.mesa_id
    WHERE p.estado = N'CERRADO'
      AND d.anulado = 0
      AND (@p_desde IS NULL OR p.fecha_cierre >= @p_desde)
      AND (@p_hasta IS NULL OR p.fecha_cierre <= @p_hasta)
      AND (@p_mesa  IS NULL OR @p_mesa = 0 OR m.numero = @p_mesa)
    GROUP BY d.nombre
    ORDER BY total DESC
    OPTION (RECOMPILE);
END
GO

-- ---------------------------------------------------------------------
-- Reporte: Gastos por Producto (salidas valorizadas)
-- ---------------------------------------------------------------------
CREATE OR ALTER PROCEDURE dbo.sp_gastos_productos_paginado
    @p_desde      DATETIME2(6),
    @p_hasta      DATETIME2(6),
    @p_producto   NVARCHAR(180),
    @p_almacen_id BIGINT,
    @p_limit      INT,
    @p_offset     INT
AS
BEGIN
    SET NOCOUNT ON;
    DECLARE @v_producto NVARCHAR(190) = CONCAT(N'%', ISNULL(@p_producto, N''), N'%');

    SELECT
        p.id                                 AS producto_id,
        p.nombre                             AS producto_nombre,
        a.id                                 AS almacen_id,
        a.nombre                             AS almacen_nombre,
        p.precio_actual                      AS precio_actual,
        SUM(m.cantidad * COALESCE(m.precio_unitario, p.precio_actual))    AS gasto_total,
        SUM(m.cantidad)                      AS cantidad_salida,
        COUNT(*) OVER ()                     AS total_registros
    FROM dbo.movimientos m
    INNER JOIN dbo.productos p ON p.id = m.producto_id
    INNER JOIN dbo.almacenes a ON a.id = m.almacen_id
    WHERE m.tipo = N'SALIDA'
      AND m.anulado = 0   -- lo anulado no se suma
      AND (@p_desde IS NULL OR m.fecha >= @p_desde)
      AND (@p_hasta IS NULL OR m.fecha <= @p_hasta)
      AND (ISNULL(@p_producto, N'') = N'' OR p.nombre LIKE @v_producto)
      AND (@p_almacen_id IS NULL OR @p_almacen_id = 0 OR a.id = @p_almacen_id)
    GROUP BY p.id, p.nombre, a.id, a.nombre, p.precio_actual
    ORDER BY gasto_total DESC
    OFFSET @p_offset ROWS FETCH NEXT @p_limit ROWS ONLY
    OPTION (RECOMPILE);
END
GO

CREATE OR ALTER PROCEDURE dbo.sp_gastos_proveedor_paginado
    @p_desde       DATETIME2(6),
    @p_hasta       DATETIME2(6),
    @p_proveedor_id BIGINT,
    @p_almacen_id  BIGINT,
    @p_limit       INT,
    @p_offset      INT
AS
BEGIN
    SET NOCOUNT ON;

    SELECT
        COALESCE(pr.id, 0)                                  AS proveedor_id,
        COALESCE(pr.nombre, N'Sin proveedor')               AS proveedor_nombre,
        a.id                                               AS almacen_id,
        a.nombre                                           AS almacen_nombre,
        SUM(COALESCE(doc.importe_total,
                     doc.cantidad * doc.precio_unitario,
                     0))                                   AS gasto_total,
        COUNT(DISTINCT oc.id)                              AS veces_compradas,
        COUNT(DISTINCT doc.producto_id)                    AS productos_afectados,
        COUNT(*) OVER ()                                   AS total_registros
    FROM dbo.movimientos m
    INNER JOIN dbo.ordenes_compra oc ON oc.id = m.orden_compra_id
    LEFT JOIN dbo.proveedores pr ON pr.id = oc.proveedor_id
    LEFT JOIN dbo.almacenes a ON a.id = oc.almacen_id
    LEFT JOIN dbo.detalle_orden_compra doc ON doc.orden_compra_id = oc.id
    WHERE m.tipo = N'INGRESO'
      AND m.anulado = 0   -- lo anulado no se suma
      AND (oc.estado IS NULL OR oc.estado <> N'ANULADA')
      AND (@p_desde IS NULL OR m.fecha >= @p_desde)
      AND (@p_hasta IS NULL OR m.fecha <= @p_hasta)
      AND (@p_proveedor_id IS NULL OR @p_proveedor_id = 0 OR COALESCE(pr.id, 0) = @p_proveedor_id)
      AND (@p_almacen_id IS NULL OR @p_almacen_id = 0 OR a.id = @p_almacen_id)
    GROUP BY COALESCE(pr.id, 0), COALESCE(pr.nombre, N'Sin proveedor'), a.id, a.nombre
    ORDER BY gasto_total DESC
    OFFSET @p_offset ROWS FETCH NEXT @p_limit ROWS ONLY
    OPTION (RECOMPILE);
END
GO

-- =====================================================================
--  CENTRO DE REPORTES
-- =====================================================================

-- ---------------------------------------------------------------------
-- Reporte de Inventario valorizado
-- ---------------------------------------------------------------------
CREATE OR ALTER PROCEDURE dbo.sp_reporte_inventario_paginado
    @p_almacen_id BIGINT,
    @p_busqueda   NVARCHAR(180),
    @p_limit      INT,
    @p_offset     INT
AS
BEGIN
    SET NOCOUNT ON;
    DECLARE @v_busqueda NVARCHAR(190) = CONCAT(N'%', ISNULL(@p_busqueda, N''), N'%');

    SELECT
        p.id                                 AS producto_id,
        p.nombre                             AS producto_nombre,
        c.nombre                             AS categoria_nombre,
        a.nombre                             AS almacen_nombre,
        p.unidad_medida                      AS unidad_medida,
        s.cantidad                           AS cantidad,
        p.stock_minimo                       AS stock_minimo,
        p.precio_actual                      AS precio_actual,
        (s.cantidad * p.precio_actual)       AS valor_total,
        CASE
            WHEN s.cantidad <= 0              THEN N'SIN STOCK'
            WHEN s.cantidad <= p.stock_minimo THEN N'CRITICO'
            ELSE N'NORMAL'
        END                                  AS situacion,
        COUNT(*) OVER ()                     AS total_registros
    FROM dbo.stock s
    INNER JOIN dbo.productos  p ON p.id = s.producto_id
    INNER JOIN dbo.almacenes  a ON a.id = s.almacen_id
    LEFT  JOIN dbo.categorias c ON c.id = p.categoria_id
    WHERE (@p_almacen_id IS NULL OR @p_almacen_id = 0 OR a.id = @p_almacen_id)
      AND (ISNULL(@p_busqueda, N'') = N''
           OR p.nombre LIKE @v_busqueda
           OR c.nombre LIKE @v_busqueda
           OR a.nombre LIKE @v_busqueda)
    ORDER BY valor_total DESC
    OFFSET @p_offset ROWS FETCH NEXT @p_limit ROWS ONLY
    OPTION (RECOMPILE);
END
GO

CREATE OR ALTER PROCEDURE dbo.sp_reporte_inventario_resumen
    @p_almacen_id BIGINT,
    @p_busqueda   NVARCHAR(180)
AS
BEGIN
    SET NOCOUNT ON;
    DECLARE @v_busqueda NVARCHAR(190) = CONCAT(N'%', ISNULL(@p_busqueda, N''), N'%');

    SELECT
        COUNT(*)                                                      AS total_items,
        ISNULL(SUM(s.cantidad * p.precio_actual), 0)                  AS valor_inventario,
        ISNULL(SUM(s.cantidad), 0)                                    AS unidades_totales,
        SUM(CASE WHEN s.cantidad <= p.stock_minimo THEN 1 ELSE 0 END) AS items_criticos,
        SUM(CASE WHEN s.cantidad <= 0 THEN 1 ELSE 0 END)              AS items_sin_stock
    FROM dbo.stock s
    INNER JOIN dbo.productos  p ON p.id = s.producto_id
    INNER JOIN dbo.almacenes  a ON a.id = s.almacen_id
    LEFT  JOIN dbo.categorias c ON c.id = p.categoria_id
    WHERE (@p_almacen_id IS NULL OR @p_almacen_id = 0 OR a.id = @p_almacen_id)
      AND (ISNULL(@p_busqueda, N'') = N''
           OR p.nombre LIKE @v_busqueda
           OR c.nombre LIKE @v_busqueda
           OR a.nombre LIKE @v_busqueda)
    OPTION (RECOMPILE);
END
GO

-- ---------------------------------------------------------------------
-- Reporte de Mermas
-- ---------------------------------------------------------------------
CREATE OR ALTER PROCEDURE dbo.sp_reporte_mermas_paginado
    @p_desde      DATETIME2(6),
    @p_hasta      DATETIME2(6),
    @p_almacen_id BIGINT,
    @p_busqueda   NVARCHAR(180),
    @p_limit      INT,
    @p_offset     INT
AS
BEGIN
    SET NOCOUNT ON;
    DECLARE @v_busqueda NVARCHAR(190) = CONCAT(N'%', ISNULL(@p_busqueda, N''), N'%');

    SELECT
        p.id                                 AS producto_id,
        p.nombre                             AS producto_nombre,
        a.nombre                             AS almacen_nombre,
        p.unidad_medida                      AS unidad_medida,
        SUM(m.cantidad)                      AS cantidad_perdida,
        p.precio_actual                      AS precio_actual,
        SUM(m.cantidad * COALESCE(m.precio_unitario, p.precio_actual))    AS perdida_total,
        COUNT(*)                             AS ocurrencias,
        COUNT(*) OVER ()                     AS total_registros
    FROM dbo.movimientos m
    INNER JOIN dbo.productos p ON p.id = m.producto_id
    INNER JOIN dbo.almacenes a ON a.id = m.almacen_id
    WHERE m.tipo = N'MERMA'
      AND m.anulado = 0   -- lo anulado no se suma
      AND (@p_desde IS NULL OR m.fecha >= @p_desde)
      AND (@p_hasta IS NULL OR m.fecha <= @p_hasta)
      AND (@p_almacen_id IS NULL OR @p_almacen_id = 0 OR a.id = @p_almacen_id)
      AND (ISNULL(@p_busqueda, N'') = N'' OR p.nombre LIKE @v_busqueda)
    GROUP BY p.id, p.nombre, a.nombre, p.unidad_medida, p.precio_actual
    ORDER BY perdida_total DESC
    OFFSET @p_offset ROWS FETCH NEXT @p_limit ROWS ONLY
    OPTION (RECOMPILE);
END
GO

-- ---------------------------------------------------------------------
-- Reporte de Movimientos (historial general)
-- ---------------------------------------------------------------------
CREATE OR ALTER PROCEDURE dbo.sp_reporte_movimientos_paginado
    @p_desde      DATETIME2(6),
    @p_hasta      DATETIME2(6),
    @p_tipo       NVARCHAR(30),
    @p_almacen_id BIGINT,
    @p_busqueda   NVARCHAR(180),
    @p_limit      INT,
    @p_offset     INT
AS
BEGIN
    SET NOCOUNT ON;
    DECLARE @v_busqueda NVARCHAR(190) = CONCAT(N'%', ISNULL(@p_busqueda, N''), N'%');

    SELECT
        m.id                                 AS id,
        m.fecha                              AS fecha,
        m.tipo                               AS tipo,
        p.nombre                             AS producto_nombre,
        a.nombre                             AS almacen_nombre,
        ad.nombre                            AS almacen_destino_nombre,
        m.cantidad                           AS cantidad,
        p.unidad_medida                      AS unidad_medida,
        (m.cantidad * COALESCE(m.precio_unitario, p.precio_actual))       AS valorizado,
        CONCAT(ISNULL(u.nombre, N''), N' ', ISNULL(u.apellido, N'')) AS usuario_nombre,
        m.anulado                            AS anulado,
        COUNT(*) OVER ()                     AS total_registros
    FROM dbo.movimientos m
    INNER JOIN dbo.productos p  ON p.id  = m.producto_id
    INNER JOIN dbo.almacenes a  ON a.id  = m.almacen_id
    LEFT  JOIN dbo.almacenes ad ON ad.id = m.almacen_destino_id
    LEFT  JOIN dbo.usuarios  u  ON u.id  = m.usuario_id
    -- El historial muestra tambien lo anulado: para eso se anula, para dejar
    -- rastro. Quien no debe sumarlo es el resumen, no el listado.
    WHERE (@p_desde IS NULL OR m.fecha >= @p_desde)
      AND (@p_hasta IS NULL OR m.fecha <= @p_hasta)
      AND (ISNULL(@p_tipo, N'') = N'' OR m.tipo = @p_tipo)
      AND (@p_almacen_id IS NULL OR @p_almacen_id = 0
           OR a.id = @p_almacen_id OR ad.id = @p_almacen_id)
      AND (ISNULL(@p_busqueda, N'') = N''
           OR p.nombre LIKE @v_busqueda
           OR a.nombre LIKE @v_busqueda)
    ORDER BY m.fecha DESC, m.id DESC
    OFFSET @p_offset ROWS FETCH NEXT @p_limit ROWS ONLY
    OPTION (RECOMPILE);
END
GO

CREATE OR ALTER PROCEDURE dbo.sp_reporte_movimientos_resumen
    @p_desde      DATETIME2(6),
    @p_hasta      DATETIME2(6),
    @p_tipo       NVARCHAR(30),
    @p_almacen_id BIGINT,
    @p_busqueda   NVARCHAR(180)
AS
BEGIN
    SET NOCOUNT ON;
    DECLARE @v_busqueda NVARCHAR(190) = CONCAT(N'%', ISNULL(@p_busqueda, N''), N'%');

    SELECT
        COUNT(*)                                                        AS total_movimientos,
        ISNULL(SUM(m.cantidad * COALESCE(m.precio_unitario, p.precio_actual)), 0)                    AS valorizado_total,
        SUM(CASE WHEN m.tipo = N'INGRESO' THEN 1 ELSE 0 END)            AS total_ingresos,
        SUM(CASE WHEN m.tipo = N'SALIDA'  THEN 1 ELSE 0 END)            AS total_salidas,
        SUM(CASE WHEN m.tipo = N'MERMA'   THEN 1 ELSE 0 END)            AS total_mermas
    FROM dbo.movimientos m
    INNER JOIN dbo.productos p  ON p.id  = m.producto_id
    INNER JOIN dbo.almacenes a  ON a.id  = m.almacen_id
    LEFT  JOIN dbo.almacenes ad ON ad.id = m.almacen_destino_id
    WHERE (@p_desde IS NULL OR m.fecha >= @p_desde)
      AND m.anulado = 0   -- lo anulado no se suma
      AND (@p_hasta IS NULL OR m.fecha <= @p_hasta)
      AND (ISNULL(@p_tipo, N'') = N'' OR m.tipo = @p_tipo)
      AND (@p_almacen_id IS NULL OR @p_almacen_id = 0
           OR a.id = @p_almacen_id OR ad.id = @p_almacen_id)
      AND (ISNULL(@p_busqueda, N'') = N''
           OR p.nombre LIKE @v_busqueda
           OR a.nombre LIKE @v_busqueda)
    OPTION (RECOMPILE);
END
GO

-- ---------------------------------------------------------------------
-- Reporte de Gastos por Producto: indicadores de cabecera
-- ---------------------------------------------------------------------
CREATE OR ALTER PROCEDURE dbo.sp_reporte_gastos_resumen
    @p_desde      DATETIME2(6),
    @p_hasta      DATETIME2(6),
    @p_producto   NVARCHAR(180),
    @p_almacen_id BIGINT
AS
BEGIN
    SET NOCOUNT ON;
    DECLARE @v_producto NVARCHAR(190) = CONCAT(N'%', ISNULL(@p_producto, N''), N'%');

    SELECT
        COUNT(DISTINCT p.id)                         AS productos_distintos,
        ISNULL(SUM(m.cantidad * COALESCE(m.precio_unitario, p.precio_actual)), 0) AS gasto_total,
        ISNULL(SUM(m.cantidad), 0)                   AS unidades_totales,
        COUNT(*)                                     AS salidas_registradas
    FROM dbo.movimientos m
    INNER JOIN dbo.productos p ON p.id = m.producto_id
    INNER JOIN dbo.almacenes a ON a.id = m.almacen_id
    WHERE m.tipo = N'SALIDA'
      AND m.anulado = 0   -- lo anulado no se suma
      AND (@p_desde IS NULL OR m.fecha >= @p_desde)
      AND (@p_hasta IS NULL OR m.fecha <= @p_hasta)
      AND (ISNULL(@p_producto, N'') = N'' OR p.nombre LIKE @v_producto)
      AND (@p_almacen_id IS NULL OR @p_almacen_id = 0 OR a.id = @p_almacen_id)
    OPTION (RECOMPILE);
END
GO

-- =====================================================================
--  PUNTO DE VENTA
-- =====================================================================

-- ---------------------------------------------------------------------
-- Clientes
-- ---------------------------------------------------------------------
CREATE OR ALTER PROCEDURE dbo.sp_clientes_paginado
    @p_busqueda NVARCHAR(180),
    @p_limit    INT,
    @p_offset   INT
AS
BEGIN
    SET NOCOUNT ON;
    DECLARE @v_busqueda NVARCHAR(190) = CONCAT(N'%', ISNULL(@p_busqueda, N''), N'%');

    SELECT
        c.id                                AS id,
        c.tipo_documento                    AS tipo_documento,
        c.numero_documento                  AS numero_documento,
        c.nombre                            AS nombre,
        c.direccion                         AS direccion,
        c.telefono                          AS telefono,
        c.correo                            AS correo,
        c.activo                            AS activo,
        (SELECT COUNT(*) FROM dbo.pedidos p WHERE p.cliente_id = c.id AND p.estado = N'CERRADO') AS compras,
        (SELECT ISNULL(SUM(p.total), 0) FROM dbo.pedidos p WHERE p.cliente_id = c.id AND p.estado = N'CERRADO') AS total_comprado,
        COUNT(*) OVER ()                    AS total_registros
    FROM dbo.clientes c
    WHERE ISNULL(@p_busqueda, N'') = N''
       OR c.nombre           LIKE @v_busqueda
       OR c.numero_documento LIKE @v_busqueda
       OR c.telefono         LIKE @v_busqueda
       OR c.correo           LIKE @v_busqueda
    ORDER BY c.id DESC
    OFFSET @p_offset ROWS FETCH NEXT @p_limit ROWS ONLY
    OPTION (RECOMPILE);
END
GO

-- ---------------------------------------------------------------------
-- Historial de turnos de caja
-- ---------------------------------------------------------------------
CREATE OR ALTER PROCEDURE dbo.sp_caja_turnos_paginado
    @p_desde  DATETIME2(6),
    @p_hasta  DATETIME2(6),
    @p_limit  INT,
    @p_offset INT
AS
BEGIN
    SET NOCOUNT ON;

    SELECT
        t.id                                AS id,
        t.estado                            AS estado,
        t.fecha_apertura                    AS fecha_apertura,
        t.fecha_cierre                      AS fecha_cierre,
        CONCAT(ua.nombre, N' ', ua.apellido) AS usuario_apertura,
        CASE WHEN uc.id IS NULL THEN NULL
             ELSE CONCAT(uc.nombre, N' ', uc.apellido) END AS usuario_cierre,
        t.monto_inicial                     AS monto_inicial,
        t.efectivo_esperado                 AS efectivo_esperado,
        t.monto_contado                     AS monto_contado,
        t.diferencia                        AS diferencia,
        (SELECT ISNULL(SUM(pg.monto), 0) FROM dbo.pagos pg WHERE pg.caja_turno_id = t.id) AS total_cobrado,
        COUNT(*) OVER ()                    AS total_registros
    FROM dbo.caja_turnos t
    INNER JOIN dbo.usuarios ua ON ua.id = t.usuario_apertura_id
    LEFT  JOIN dbo.usuarios uc ON uc.id = t.usuario_cierre_id
    WHERE (@p_desde IS NULL OR t.fecha_apertura >= @p_desde)
      AND (@p_hasta IS NULL OR t.fecha_apertura <= @p_hasta)
    ORDER BY t.id DESC
    OFFSET @p_offset ROWS FETCH NEXT @p_limit ROWS ONLY
    OPTION (RECOMPILE);
END
GO

-- ---------------------------------------------------------------------
-- Comprobantes emitidos
-- ---------------------------------------------------------------------
CREATE OR ALTER PROCEDURE dbo.sp_comprobantes_paginado
    @p_desde    DATETIME2(6),
    @p_hasta    DATETIME2(6),
    @p_tipo     NVARCHAR(20),
    @p_busqueda NVARCHAR(180),
    @p_limit    INT,
    @p_offset   INT
AS
BEGIN
    SET NOCOUNT ON;
    DECLARE @v_busqueda NVARCHAR(190) = CONCAT(N'%', ISNULL(@p_busqueda, N''), N'%');

    SELECT
        c.id                                AS id,
        c.pedido_id                         AS pedido_id,
        c.tipo                              AS tipo,
        c.numero                            AS numero,
        c.fecha_emision                     AS fecha_emision,
        c.cliente_documento                 AS cliente_documento,
        c.cliente_nombre                    AS cliente_nombre,
        c.op_gravada                        AS op_gravada,
        c.igv                               AS igv,
        c.total                             AS total,
        c.estado                            AS estado,
        c.estado_sunat                      AS estado_sunat,
        COUNT(*) OVER ()                    AS total_registros
    FROM dbo.comprobantes c
    WHERE (@p_desde IS NULL OR c.fecha_emision >= @p_desde)
      AND (@p_hasta IS NULL OR c.fecha_emision <= @p_hasta)
      AND (ISNULL(@p_tipo, N'') = N'' OR c.tipo = @p_tipo)
      AND (ISNULL(@p_busqueda, N'') = N''
           OR c.numero            LIKE @v_busqueda
           OR c.cliente_nombre    LIKE @v_busqueda
           OR c.cliente_documento LIKE @v_busqueda)
    ORDER BY c.fecha_emision DESC, c.id DESC
    OFFSET @p_offset ROWS FETCH NEXT @p_limit ROWS ONLY
    OPTION (RECOMPILE);
END
GO

-- =====================================================================
--  RESERVAS, TURNOS Y REPORTES COMERCIALES
-- =====================================================================

-- ---------------------------------------------------------------------
-- Reservas
-- ---------------------------------------------------------------------
CREATE OR ALTER PROCEDURE dbo.sp_reservas_paginado
    @p_desde    DATETIME2(6),
    @p_hasta    DATETIME2(6),
    @p_estado   NVARCHAR(20),
    @p_busqueda NVARCHAR(180),
    @p_limit    INT,
    @p_offset   INT
AS
BEGIN
    SET NOCOUNT ON;
    DECLARE @v_busqueda NVARCHAR(190) = CONCAT(N'%', ISNULL(@p_busqueda, N''), N'%');

    SELECT
        r.id                                AS id,
        r.fecha_hora                        AS fecha_hora,
        r.nombre_contacto                   AS nombre_contacto,
        r.telefono                          AS telefono,
        r.personas                          AS personas,
        r.estado                            AS estado,
        r.observacion                       AS observacion,
        r.mesa_id                           AS mesa_id,
        m.numero                            AS numero_mesa,
        r.cliente_id                        AS cliente_id,
        COUNT(*) OVER ()                    AS total_registros
    FROM dbo.reservas r
    LEFT JOIN dbo.mesas_restaurante m ON m.id = r.mesa_id
    WHERE (@p_desde IS NULL OR r.fecha_hora >= @p_desde)
      AND (@p_hasta IS NULL OR r.fecha_hora <= @p_hasta)
      AND (ISNULL(@p_estado, N'') = N'' OR r.estado = @p_estado)
      AND (ISNULL(@p_busqueda, N'') = N''
           OR r.nombre_contacto LIKE @v_busqueda
           OR r.telefono        LIKE @v_busqueda)
    ORDER BY r.fecha_hora ASC, r.id ASC
    OFFSET @p_offset ROWS FETCH NEXT @p_limit ROWS ONLY
    OPTION (RECOMPILE);
END
GO

-- ---------------------------------------------------------------------
-- Turnos de trabajo con productividad
-- Cuentas atendidas = pedidos abiertos por el trabajador dentro de su
-- horario real (o programado si aun no marco entrada/salida).
-- Tardanza = minutos completos entre el inicio programado y la entrada.
-- ---------------------------------------------------------------------
CREATE OR ALTER PROCEDURE dbo.sp_turnos_paginado
    @p_desde      DATETIME2(6),
    @p_hasta      DATETIME2(6),
    @p_usuario_id BIGINT,
    @p_limit      INT,
    @p_offset     INT
AS
BEGIN
    SET NOCOUNT ON;

    SELECT
        t.id                                AS id,
        t.usuario_id                        AS usuario_id,
        CONCAT(u.nombre, N' ', u.apellido)  AS usuario_nombre,
        rl.nombre                           AS rol_nombre,
        t.tipo                              AS tipo,
        t.inicio_programado                 AS inicio_programado,
        t.fin_programado                    AS fin_programado,
        t.entrada_real                      AS entrada_real,
        t.salida_real                       AS salida_real,
        t.estado                            AS estado,
        CASE
            WHEN t.entrada_real IS NULL THEN NULL
            WHEN DATEDIFF_BIG(SECOND, t.inicio_programado, t.entrada_real) > 0
                 THEN DATEDIFF_BIG(SECOND, t.inicio_programado, t.entrada_real) / 60
            ELSE 0
        END                                 AS minutos_tardanza,
        (SELECT COUNT(*) FROM dbo.pedidos p
          WHERE p.mozo_id = t.usuario_id AND p.estado = N'CERRADO'
            AND p.fecha_apertura >= COALESCE(t.entrada_real, t.inicio_programado)
            AND p.fecha_apertura <= COALESCE(t.salida_real, t.fin_programado)) AS cuentas_atendidas,
        (SELECT ISNULL(SUM(p.total), 0) FROM dbo.pedidos p
          WHERE p.mozo_id = t.usuario_id AND p.estado = N'CERRADO'
            AND p.fecha_apertura >= COALESCE(t.entrada_real, t.inicio_programado)
            AND p.fecha_apertura <= COALESCE(t.salida_real, t.fin_programado)) AS total_vendido,
        COUNT(*) OVER ()                    AS total_registros
    FROM dbo.turnos_trabajo t
    INNER JOIN dbo.usuarios u  ON u.id  = t.usuario_id
    LEFT  JOIN dbo.roles    rl ON rl.id = u.rol_id
    WHERE (@p_desde IS NULL OR t.inicio_programado >= @p_desde)
      AND (@p_hasta IS NULL OR t.inicio_programado <= @p_hasta)
      AND (@p_usuario_id IS NULL OR @p_usuario_id = 0 OR t.usuario_id = @p_usuario_id)
    ORDER BY t.inicio_programado DESC, t.id DESC
    OFFSET @p_offset ROWS FETCH NEXT @p_limit ROWS ONLY
    OPTION (RECOMPILE);
END
GO

-- ---------------------------------------------------------------------
-- Reporte: cobros por medio de pago
-- ---------------------------------------------------------------------
CREATE OR ALTER PROCEDURE dbo.sp_reporte_pagos_paginado
    @p_desde    DATETIME2(6),
    @p_hasta    DATETIME2(6),
    @p_busqueda NVARCHAR(180),
    @p_limit    INT,
    @p_offset   INT
AS
BEGIN
    SET NOCOUNT ON;
    DECLARE @v_busqueda NVARCHAR(190) = CONCAT(N'%', ISNULL(@p_busqueda, N''), N'%');

    SELECT
        CAST(pg.fecha AS DATE)              AS dia,
        pg.metodo                           AS metodo,
        COUNT(*)                            AS operaciones,
        SUM(pg.monto)                       AS monto,
        COUNT(*) OVER ()                    AS total_registros
    FROM dbo.pagos pg
    WHERE (@p_desde IS NULL OR pg.fecha >= @p_desde)
      AND (@p_hasta IS NULL OR pg.fecha <= @p_hasta)
      AND (ISNULL(@p_busqueda, N'') = N'' OR pg.metodo LIKE @v_busqueda)
    GROUP BY CAST(pg.fecha AS DATE), pg.metodo
    ORDER BY dia DESC, monto DESC
    OFFSET @p_offset ROWS FETCH NEXT @p_limit ROWS ONLY
    OPTION (RECOMPILE);
END
GO

CREATE OR ALTER PROCEDURE dbo.sp_reporte_pagos_resumen
    @p_desde DATETIME2(6),
    @p_hasta DATETIME2(6)
AS
BEGIN
    SET NOCOUNT ON;

    SELECT
        ISNULL(SUM(pg.monto), 0)                                                   AS total_cobrado,
        COUNT(DISTINCT pg.pedido_id)                                               AS cuentas,
        ISNULL(SUM(CASE WHEN pg.metodo = N'EFECTIVO'  THEN pg.monto ELSE 0 END), 0) AS efectivo,
        ISNULL(SUM(CASE WHEN pg.metodo <> N'EFECTIVO' THEN pg.monto ELSE 0 END), 0) AS digital
    FROM dbo.pagos pg
    WHERE (@p_desde IS NULL OR pg.fecha >= @p_desde)
      AND (@p_hasta IS NULL OR pg.fecha <= @p_hasta)
    OPTION (RECOMPILE);
END
GO

-- =====================================================================
--  SISTEMA
-- =====================================================================

-- ---------------------------------------------------------------------
-- Auditoria de cambios
-- ---------------------------------------------------------------------
CREATE OR ALTER PROCEDURE dbo.sp_auditoria_paginado
    @p_desde    DATETIME2(6),
    @p_hasta    DATETIME2(6),
    @p_accion   NVARCHAR(20),
    @p_busqueda NVARCHAR(180),
    @p_limit    INT,
    @p_offset   INT
AS
BEGIN
    SET NOCOUNT ON;
    DECLARE @v_busqueda NVARCHAR(190) = CONCAT(N'%', ISNULL(@p_busqueda, N''), N'%');

    SELECT
        a.id                                AS id,
        a.fecha                             AS fecha,
        a.tabla                             AS tabla,
        a.entidad                           AS entidad,
        a.registro_id                       AS registro_id,
        a.accion                            AS accion,
        a.usuario_id                        AS usuario_id,
        LTRIM(RTRIM(CONCAT(ISNULL(u.nombre, N''), N' ', ISNULL(u.apellido, N'')))) AS usuario_nombre,
        a.campos_modificados                AS campos_modificados,
        a.ip                                AS ip,
        COUNT(*) OVER ()                    AS total_registros
    FROM dbo.auditoria_log a
    LEFT JOIN dbo.usuarios u ON u.id = a.usuario_id
    WHERE (@p_desde IS NULL OR a.fecha >= @p_desde)
      AND (@p_hasta IS NULL OR a.fecha <= @p_hasta)
      AND (ISNULL(@p_accion, N'') = N'' OR a.accion = @p_accion)
      AND (ISNULL(@p_busqueda, N'') = N''
           OR a.tabla              LIKE @v_busqueda
           OR a.registro_id        LIKE @v_busqueda
           OR a.campos_modificados LIKE @v_busqueda
           OR u.nombre             LIKE @v_busqueda
           OR u.apellido           LIKE @v_busqueda
           OR u.username           LIKE @v_busqueda)
    ORDER BY a.fecha DESC, a.id DESC
    OFFSET @p_offset ROWS FETCH NEXT @p_limit ROWS ONLY
    OPTION (RECOMPILE);
END
GO
