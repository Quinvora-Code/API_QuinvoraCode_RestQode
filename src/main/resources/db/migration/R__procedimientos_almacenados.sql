-- =====================================================================
--  Sistema Loloyta - Procedimientos almacenados
-- ---------------------------------------------------------------------
--  Migracion REPETIBLE de Flyway: se vuelve a aplicar automaticamente
--  cada vez que cambia el contenido de este archivo, asi los SP de todos
--  los entornos quedan siempre iguales al codigo. No hace falta
--  ejecutarlo a mano.
--
--  Convencion: cada SP recibe p_limit / p_offset y devuelve, ademas de
--  las columnas del listado, la columna total_registros con el total de
--  filas que cumplen el filtro. Asi una sola llamada resuelve la pagina
--  y el conteo.
-- =====================================================================

DELIMITER $$

-- ---------------------------------------------------------------------
-- Catalogo de Productos
-- ---------------------------------------------------------------------
DROP PROCEDURE IF EXISTS sp_productos_paginado$$
CREATE PROCEDURE sp_productos_paginado(
    IN p_busqueda VARCHAR(180),
    IN p_limit    INT,
    IN p_offset   INT
)
BEGIN
    DECLARE v_busqueda VARCHAR(190);
    SET v_busqueda = CONCAT('%', IFNULL(p_busqueda, ''), '%');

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
    FROM productos p
    LEFT JOIN categorias c ON c.id = p.categoria_id
    WHERE IFNULL(p_busqueda, '') = ''
       OR p.nombre        LIKE v_busqueda
       OR p.descripcion   LIKE v_busqueda
       OR p.unidad_medida LIKE v_busqueda
       OR c.nombre        LIKE v_busqueda
    ORDER BY p.id DESC
    LIMIT p_limit OFFSET p_offset;
END$$

-- ---------------------------------------------------------------------
-- Menu y Carta
-- ---------------------------------------------------------------------
DROP PROCEDURE IF EXISTS sp_carta_paginado$$
CREATE PROCEDURE sp_carta_paginado(
    IN p_busqueda VARCHAR(180),
    IN p_tipo     VARCHAR(20),
    IN p_limit    INT,
    IN p_offset   INT
)
BEGIN
    DECLARE v_busqueda VARCHAR(190);
    SET v_busqueda = CONCAT('%', IFNULL(p_busqueda, ''), '%');

    SELECT
        k.carta_id                          AS id,
        k.nombre                            AS nombre,
        k.tipo                              AS tipo,
        k.precio                            AS precio,
        k.disponible                        AS disponible,
        COUNT(*) OVER ()                    AS total_registros
    FROM carta k
    WHERE (IFNULL(p_busqueda, '') = '' OR k.nombre LIKE v_busqueda)
      AND (IFNULL(p_tipo, '') = ''     OR k.tipo = p_tipo)
    ORDER BY k.carta_id DESC
    LIMIT p_limit OFFSET p_offset;
END$$

-- ---------------------------------------------------------------------
-- Inventario Actual (stock por almacen)
-- ---------------------------------------------------------------------
DROP PROCEDURE IF EXISTS sp_stock_paginado$$
CREATE PROCEDURE sp_stock_paginado(
    IN p_busqueda   VARCHAR(180),
    IN p_almacen_id BIGINT,
    IN p_limit      INT,
    IN p_offset     INT
)
BEGIN
    DECLARE v_busqueda VARCHAR(190);
    SET v_busqueda = CONCAT('%', IFNULL(p_busqueda, ''), '%');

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
        COUNT(*) OVER ()                    AS total_registros
    FROM stock s
    INNER JOIN productos  p  ON p.id  = s.producto_id
    INNER JOIN almacenes  a  ON a.id  = s.almacen_id
    LEFT  JOIN proveedores pr ON pr.id = s.proveedor_id
    WHERE (p_almacen_id IS NULL OR p_almacen_id = 0 OR a.id = p_almacen_id)
      AND (IFNULL(p_busqueda, '') = ''
           OR p.nombre      LIKE v_busqueda
           OR p.descripcion LIKE v_busqueda
           OR a.nombre      LIKE v_busqueda
           OR pr.nombre     LIKE v_busqueda)
    ORDER BY a.nombre ASC, p.nombre ASC
    LIMIT p_limit OFFSET p_offset;
END$$

-- ---------------------------------------------------------------------
-- Auditoria de Stock: todos los productos activos, marcando cuales ya
-- estan asignados al almacen auditado.
-- ---------------------------------------------------------------------
DROP PROCEDURE IF EXISTS sp_stock_auditoria_paginado$$
CREATE PROCEDURE sp_stock_auditoria_paginado(
    IN p_almacen_id BIGINT,
    IN p_busqueda   VARCHAR(180),
    IN p_limit      INT,
    IN p_offset     INT
)
BEGIN
    DECLARE v_busqueda VARCHAR(190);
    SET v_busqueda = CONCAT('%', IFNULL(p_busqueda, ''), '%');

    SELECT
        p.id                                AS producto_id,
        p.nombre                            AS producto_nombre,
        p.descripcion                       AS producto_descripcion,
        p.unidad_medida                     AS unidad_medida,
        c.nombre                            AS categoria_nombre,
        s.id                                AS stock_id,
        (s.id IS NOT NULL)                  AS asignado,
        s.cantidad                          AS cantidad,
        pr.id                               AS proveedor_id,
        pr.nombre                           AS proveedor_nombre,
        COUNT(*) OVER ()                    AS total_registros
    FROM productos p
    LEFT JOIN categorias  c  ON c.id  = p.categoria_id
    LEFT JOIN stock       s  ON s.producto_id = p.id AND s.almacen_id = p_almacen_id
    LEFT JOIN proveedores pr ON pr.id = s.proveedor_id
    WHERE p.activo = 1
      AND (IFNULL(p_busqueda, '') = ''
           OR p.nombre      LIKE v_busqueda
           OR p.descripcion LIKE v_busqueda
           OR c.nombre      LIKE v_busqueda)
    ORDER BY p.nombre ASC
    LIMIT p_limit OFFSET p_offset;
END$$

-- ---------------------------------------------------------------------
-- Locales Destino
-- ---------------------------------------------------------------------
DROP PROCEDURE IF EXISTS sp_locales_paginado$$
CREATE PROCEDURE sp_locales_paginado(
    IN p_busqueda VARCHAR(180),
    IN p_limit    INT,
    IN p_offset   INT
)
BEGIN
    DECLARE v_busqueda VARCHAR(190);
    SET v_busqueda = CONCAT('%', IFNULL(p_busqueda, ''), '%');

    SELECT
        l.id                                AS id,
        l.nombre                            AS nombre,
        l.ubicacion                         AS ubicacion,
        l.activo                            AS activo,
        l.tiene_areas                       AS tiene_areas,
        l.fecha_creacion                    AS fecha_creacion,
        a.id                                AS almacen_id,
        a.nombre                            AS almacen_nombre,
        (SELECT COUNT(*) FROM areas ar WHERE ar.local_id = l.id) AS total_areas,
        COUNT(*) OVER ()                    AS total_registros
    FROM locales l
    LEFT JOIN almacenes a ON a.id = l.almacen_id
    WHERE IFNULL(p_busqueda, '') = ''
       OR l.nombre    LIKE v_busqueda
       OR l.ubicacion LIKE v_busqueda
       OR a.nombre    LIKE v_busqueda
    ORDER BY l.id DESC
    LIMIT p_limit OFFSET p_offset;
END$$

-- ---------------------------------------------------------------------
-- Proveedores
-- ---------------------------------------------------------------------
DROP PROCEDURE IF EXISTS sp_proveedores_paginado$$
CREATE PROCEDURE sp_proveedores_paginado(
    IN p_busqueda VARCHAR(180),
    IN p_limit    INT,
    IN p_offset   INT
)
BEGIN
    DECLARE v_busqueda VARCHAR(190);
    SET v_busqueda = CONCAT('%', IFNULL(p_busqueda, ''), '%');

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
    FROM proveedores pr
    WHERE IFNULL(p_busqueda, '') = ''
       OR pr.nombre   LIKE v_busqueda
       OR pr.ruc      LIKE v_busqueda
       OR pr.correo   LIKE v_busqueda
       OR pr.telefono LIKE v_busqueda
    ORDER BY pr.id DESC
    LIMIT p_limit OFFSET p_offset;
END$$

-- ---------------------------------------------------------------------
-- Usuarios
-- ---------------------------------------------------------------------
DROP PROCEDURE IF EXISTS sp_usuarios_paginado$$
CREATE PROCEDURE sp_usuarios_paginado(
    IN p_busqueda VARCHAR(180),
    IN p_limit    INT,
    IN p_offset   INT
)
BEGIN
    DECLARE v_busqueda VARCHAR(190);
    SET v_busqueda = CONCAT('%', IFNULL(p_busqueda, ''), '%');

    SELECT
        u.id                                AS id,
        u.nombre                            AS nombre,
        u.apellido                          AS apellido,
        u.username                          AS username,
        u.correo                            AS correo,
        u.dni                                AS dni,
        u.telefono                          AS telefono,
        u.activo                            AS activo,
        u.puede_salida_entre_almacenes      AS puede_salida_entre_almacenes,
        u.fecha_creacion                    AS fecha_creacion,
        u.ultimo_acceso                     AS ultimo_acceso,
        r.id                                AS rol_id,
        r.nombre                            AS rol_nombre,
        COUNT(*) OVER ()                    AS total_registros
    FROM usuarios u
    LEFT JOIN roles r ON r.id = u.rol_id
    WHERE IFNULL(p_busqueda, '') = ''
       OR u.nombre   LIKE v_busqueda
       OR u.apellido LIKE v_busqueda
       OR u.username LIKE v_busqueda
       OR u.correo   LIKE v_busqueda
       OR u.dni      LIKE v_busqueda
       OR r.nombre   LIKE v_busqueda
    ORDER BY u.id DESC
    LIMIT p_limit OFFSET p_offset;
END$$

-- ---------------------------------------------------------------------
-- Ventas del Restaurante: listado paginado de platillos cobrados
-- Lee de las cuentas cerradas (pedidos + pedido_detalle).
-- ---------------------------------------------------------------------
DROP PROCEDURE IF EXISTS sp_ventas_paginado$$
CREATE PROCEDURE sp_ventas_paginado(
    IN p_desde    DATETIME,
    IN p_hasta    DATETIME,
    IN p_busqueda VARCHAR(180),
    IN p_mesa     INT,
    IN p_limit    INT,
    IN p_offset   INT
)
BEGIN
    DECLARE v_busqueda VARCHAR(190);
    SET v_busqueda = CONCAT('%', IFNULL(p_busqueda, ''), '%');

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
    FROM pedido_detalle d
    INNER JOIN pedidos p           ON p.id = d.pedido_id
    LEFT  JOIN mesas_restaurante m ON m.id = p.mesa_id
    WHERE p.estado = 'CERRADO'
      AND d.anulado = 0
      AND (p_desde IS NULL OR p.fecha_cierre >= p_desde)
      AND (p_hasta IS NULL OR p.fecha_cierre <= p_hasta)
      AND (p_mesa  IS NULL OR p_mesa = 0 OR m.numero = p_mesa)
      AND (IFNULL(p_busqueda, '') = ''
           OR d.nombre LIKE v_busqueda
           OR d.nota   LIKE v_busqueda)
    ORDER BY p.fecha_cierre DESC, d.id DESC
    LIMIT p_limit OFFSET p_offset;
END$$

-- ---------------------------------------------------------------------
-- Ventas del Restaurante: indicadores del periodo filtrado
-- ticket_promedio = venta promedio por cuenta cobrada
-- ---------------------------------------------------------------------
DROP PROCEDURE IF EXISTS sp_ventas_resumen$$
CREATE PROCEDURE sp_ventas_resumen(
    IN p_desde    DATETIME,
    IN p_hasta    DATETIME,
    IN p_busqueda VARCHAR(180),
    IN p_mesa     INT
)
BEGIN
    DECLARE v_busqueda VARCHAR(190);
    SET v_busqueda = CONCAT('%', IFNULL(p_busqueda, ''), '%');

    SELECT
        COUNT(DISTINCT p.id)                                         AS cuentas,
        IFNULL(SUM(d.cantidad), 0)                                   AS total_items,
        IFNULL(SUM(d.subtotal), 0)                                   AS total_vendido,
        IFNULL(SUM(d.subtotal) / NULLIF(COUNT(DISTINCT p.id), 0), 0) AS ticket_promedio,
        COUNT(DISTINCT p.mesa_id)                                    AS mesas_atendidas,
        COUNT(DISTINCT DATE(p.fecha_cierre))                         AS dias_con_ventas,
        MIN(p.fecha_cierre)                                          AS primera_venta,
        MAX(p.fecha_cierre)                                          AS ultima_venta
    FROM pedido_detalle d
    INNER JOIN pedidos p           ON p.id = d.pedido_id
    LEFT  JOIN mesas_restaurante m ON m.id = p.mesa_id
    WHERE p.estado = 'CERRADO'
      AND d.anulado = 0
      AND (p_desde IS NULL OR p.fecha_cierre >= p_desde)
      AND (p_hasta IS NULL OR p.fecha_cierre <= p_hasta)
      AND (p_mesa  IS NULL OR p_mesa = 0 OR m.numero = p_mesa)
      AND (IFNULL(p_busqueda, '') = ''
           OR d.nombre LIKE v_busqueda
           OR d.nota   LIKE v_busqueda);
END$$

-- ---------------------------------------------------------------------
-- Ventas del Restaurante: serie diaria para el grafico
-- ---------------------------------------------------------------------
DROP PROCEDURE IF EXISTS sp_ventas_por_dia$$
CREATE PROCEDURE sp_ventas_por_dia(
    IN p_desde    DATETIME,
    IN p_hasta    DATETIME,
    IN p_busqueda VARCHAR(180),
    IN p_mesa     INT
)
BEGIN
    DECLARE v_busqueda VARCHAR(190);
    SET v_busqueda = CONCAT('%', IFNULL(p_busqueda, ''), '%');

    SELECT
        DATE(p.fecha_cierre)                 AS dia,
        IFNULL(SUM(d.cantidad), 0)           AS items,
        IFNULL(SUM(d.subtotal), 0)           AS total
    FROM pedido_detalle d
    INNER JOIN pedidos p           ON p.id = d.pedido_id
    LEFT  JOIN mesas_restaurante m ON m.id = p.mesa_id
    WHERE p.estado = 'CERRADO'
      AND d.anulado = 0
      AND (p_desde IS NULL OR p.fecha_cierre >= p_desde)
      AND (p_hasta IS NULL OR p.fecha_cierre <= p_hasta)
      AND (p_mesa  IS NULL OR p_mesa = 0 OR m.numero = p_mesa)
      AND (IFNULL(p_busqueda, '') = ''
           OR d.nombre LIKE v_busqueda
           OR d.nota   LIKE v_busqueda)
    GROUP BY DATE(p.fecha_cierre)
    ORDER BY dia ASC;
END$$

-- ---------------------------------------------------------------------
-- Ventas del Restaurante: ranking de platillos
-- ---------------------------------------------------------------------
DROP PROCEDURE IF EXISTS sp_ventas_top_productos$$
CREATE PROCEDURE sp_ventas_top_productos(
    IN p_desde  DATETIME,
    IN p_hasta  DATETIME,
    IN p_mesa   INT,
    IN p_limite INT
)
BEGIN
    SELECT
        d.nombre                             AS nombre,
        IFNULL(SUM(d.cantidad), 0)           AS cantidad,
        IFNULL(SUM(d.subtotal), 0)           AS total
    FROM pedido_detalle d
    INNER JOIN pedidos p           ON p.id = d.pedido_id
    LEFT  JOIN mesas_restaurante m ON m.id = p.mesa_id
    WHERE p.estado = 'CERRADO'
      AND d.anulado = 0
      AND (p_desde IS NULL OR p.fecha_cierre >= p_desde)
      AND (p_hasta IS NULL OR p.fecha_cierre <= p_hasta)
      AND (p_mesa  IS NULL OR p_mesa = 0 OR m.numero = p_mesa)
    GROUP BY d.nombre
    ORDER BY total DESC
    LIMIT p_limite;
END$$

-- ---------------------------------------------------------------------
-- Reporte: Gastos por Producto (salidas valorizadas)
-- Sustituye las dos consultas JPA (listado + conteo) por una sola.
-- ---------------------------------------------------------------------
DROP PROCEDURE IF EXISTS sp_gastos_productos_paginado$$
CREATE PROCEDURE sp_gastos_productos_paginado(
    IN p_desde      DATETIME,
    IN p_hasta      DATETIME,
    IN p_producto   VARCHAR(180),
    IN p_almacen_id BIGINT,
    IN p_limit      INT,
    IN p_offset     INT
)
BEGIN
    DECLARE v_producto VARCHAR(190);
    SET v_producto = CONCAT('%', IFNULL(p_producto, ''), '%');

    SELECT
        p.id                                 AS producto_id,
        p.nombre                             AS producto_nombre,
        a.id                                 AS almacen_id,
        a.nombre                             AS almacen_nombre,
        p.precio_actual                      AS precio_actual,
        SUM(m.cantidad * p.precio_actual)    AS gasto_total,
        SUM(m.cantidad)                      AS cantidad_salida,
        COUNT(*) OVER ()                     AS total_registros
    FROM movimientos m
    INNER JOIN productos p ON p.id = m.producto_id
    INNER JOIN almacenes a ON a.id = m.almacen_id
    WHERE m.tipo = 'SALIDA'
      AND (p_desde IS NULL OR m.fecha >= p_desde)
      AND (p_hasta IS NULL OR m.fecha <= p_hasta)
      AND (IFNULL(p_producto, '') = '' OR p.nombre LIKE v_producto)
      AND (p_almacen_id IS NULL OR p_almacen_id = 0 OR a.id = p_almacen_id)
    GROUP BY p.id, p.nombre, a.id, a.nombre, p.precio_actual
    ORDER BY gasto_total DESC
    LIMIT p_limit OFFSET p_offset;
END$$

-- =====================================================================
--  CENTRO DE REPORTES
-- =====================================================================

-- ---------------------------------------------------------------------
-- Reporte de Inventario valorizado
-- ---------------------------------------------------------------------
DROP PROCEDURE IF EXISTS sp_reporte_inventario_paginado$$
CREATE PROCEDURE sp_reporte_inventario_paginado(
    IN p_almacen_id BIGINT,
    IN p_busqueda   VARCHAR(180),
    IN p_limit      INT,
    IN p_offset     INT
)
BEGIN
    DECLARE v_busqueda VARCHAR(190);
    SET v_busqueda = CONCAT('%', IFNULL(p_busqueda, ''), '%');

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
            WHEN s.cantidad <= 0             THEN 'SIN STOCK'
            WHEN s.cantidad <= p.stock_minimo THEN 'CRITICO'
            ELSE 'NORMAL'
        END                                  AS situacion,
        COUNT(*) OVER ()                     AS total_registros
    FROM stock s
    INNER JOIN productos  p ON p.id = s.producto_id
    INNER JOIN almacenes  a ON a.id = s.almacen_id
    LEFT  JOIN categorias c ON c.id = p.categoria_id
    WHERE (p_almacen_id IS NULL OR p_almacen_id = 0 OR a.id = p_almacen_id)
      AND (IFNULL(p_busqueda, '') = ''
           OR p.nombre LIKE v_busqueda
           OR c.nombre LIKE v_busqueda
           OR a.nombre LIKE v_busqueda)
    ORDER BY valor_total DESC
    LIMIT p_limit OFFSET p_offset;
END$$

DROP PROCEDURE IF EXISTS sp_reporte_inventario_resumen$$
CREATE PROCEDURE sp_reporte_inventario_resumen(
    IN p_almacen_id BIGINT,
    IN p_busqueda   VARCHAR(180)
)
BEGIN
    DECLARE v_busqueda VARCHAR(190);
    SET v_busqueda = CONCAT('%', IFNULL(p_busqueda, ''), '%');

    SELECT
        COUNT(*)                                            AS total_items,
        IFNULL(SUM(s.cantidad * p.precio_actual), 0)        AS valor_inventario,
        IFNULL(SUM(s.cantidad), 0)                          AS unidades_totales,
        SUM(CASE WHEN s.cantidad <= p.stock_minimo THEN 1 ELSE 0 END) AS items_criticos,
        SUM(CASE WHEN s.cantidad <= 0 THEN 1 ELSE 0 END)    AS items_sin_stock
    FROM stock s
    INNER JOIN productos  p ON p.id = s.producto_id
    INNER JOIN almacenes  a ON a.id = s.almacen_id
    LEFT  JOIN categorias c ON c.id = p.categoria_id
    WHERE (p_almacen_id IS NULL OR p_almacen_id = 0 OR a.id = p_almacen_id)
      AND (IFNULL(p_busqueda, '') = ''
           OR p.nombre LIKE v_busqueda
           OR c.nombre LIKE v_busqueda
           OR a.nombre LIKE v_busqueda);
END$$

-- ---------------------------------------------------------------------
-- Reporte de Mermas
-- ---------------------------------------------------------------------
DROP PROCEDURE IF EXISTS sp_reporte_mermas_paginado$$
CREATE PROCEDURE sp_reporte_mermas_paginado(
    IN p_desde      DATETIME,
    IN p_hasta      DATETIME,
    IN p_almacen_id BIGINT,
    IN p_busqueda   VARCHAR(180),
    IN p_limit      INT,
    IN p_offset     INT
)
BEGIN
    DECLARE v_busqueda VARCHAR(190);
    SET v_busqueda = CONCAT('%', IFNULL(p_busqueda, ''), '%');

    SELECT
        p.id                                 AS producto_id,
        p.nombre                             AS producto_nombre,
        a.nombre                             AS almacen_nombre,
        p.unidad_medida                      AS unidad_medida,
        SUM(m.cantidad)                      AS cantidad_perdida,
        p.precio_actual                      AS precio_actual,
        SUM(m.cantidad * p.precio_actual)    AS perdida_total,
        COUNT(*)                             AS ocurrencias,
        COUNT(*) OVER ()                     AS total_registros
    FROM movimientos m
    INNER JOIN productos p ON p.id = m.producto_id
    INNER JOIN almacenes a ON a.id = m.almacen_id
    WHERE m.tipo = 'MERMA'
      AND (p_desde IS NULL OR m.fecha >= p_desde)
      AND (p_hasta IS NULL OR m.fecha <= p_hasta)
      AND (p_almacen_id IS NULL OR p_almacen_id = 0 OR a.id = p_almacen_id)
      AND (IFNULL(p_busqueda, '') = '' OR p.nombre LIKE v_busqueda)
    GROUP BY p.id, p.nombre, a.nombre, p.unidad_medida, p.precio_actual
    ORDER BY perdida_total DESC
    LIMIT p_limit OFFSET p_offset;
END$$

-- ---------------------------------------------------------------------
-- Reporte de Movimientos (historial general)
-- ---------------------------------------------------------------------
DROP PROCEDURE IF EXISTS sp_reporte_movimientos_paginado$$
CREATE PROCEDURE sp_reporte_movimientos_paginado(
    IN p_desde      DATETIME,
    IN p_hasta      DATETIME,
    IN p_tipo       VARCHAR(30),
    IN p_almacen_id BIGINT,
    IN p_busqueda   VARCHAR(180),
    IN p_limit      INT,
    IN p_offset     INT
)
BEGIN
    DECLARE v_busqueda VARCHAR(190);
    SET v_busqueda = CONCAT('%', IFNULL(p_busqueda, ''), '%');

    SELECT
        m.id                                 AS id,
        m.fecha                              AS fecha,
        m.tipo                               AS tipo,
        p.nombre                             AS producto_nombre,
        a.nombre                             AS almacen_nombre,
        ad.nombre                            AS almacen_destino_nombre,
        m.cantidad                           AS cantidad,
        p.unidad_medida                      AS unidad_medida,
        (m.cantidad * p.precio_actual)       AS valorizado,
        CONCAT(IFNULL(u.nombre, ''), ' ', IFNULL(u.apellido, '')) AS usuario_nombre,
        COUNT(*) OVER ()                     AS total_registros
    FROM movimientos m
    INNER JOIN productos p  ON p.id  = m.producto_id
    INNER JOIN almacenes a  ON a.id  = m.almacen_id
    LEFT  JOIN almacenes ad ON ad.id = m.almacen_destino_id
    LEFT  JOIN usuarios  u  ON u.id  = m.usuario_id
    WHERE (p_desde IS NULL OR m.fecha >= p_desde)
      AND (p_hasta IS NULL OR m.fecha <= p_hasta)
      AND (IFNULL(p_tipo, '') = '' OR m.tipo = p_tipo)
      AND (p_almacen_id IS NULL OR p_almacen_id = 0
           OR a.id = p_almacen_id OR ad.id = p_almacen_id)
      AND (IFNULL(p_busqueda, '') = ''
           OR p.nombre LIKE v_busqueda
           OR a.nombre LIKE v_busqueda)
    ORDER BY m.fecha DESC, m.id DESC
    LIMIT p_limit OFFSET p_offset;
END$$

DROP PROCEDURE IF EXISTS sp_reporte_movimientos_resumen$$
CREATE PROCEDURE sp_reporte_movimientos_resumen(
    IN p_desde      DATETIME,
    IN p_hasta      DATETIME,
    IN p_tipo       VARCHAR(30),
    IN p_almacen_id BIGINT,
    IN p_busqueda   VARCHAR(180)
)
BEGIN
    DECLARE v_busqueda VARCHAR(190);
    SET v_busqueda = CONCAT('%', IFNULL(p_busqueda, ''), '%');

    SELECT
        COUNT(*)                                                        AS total_movimientos,
        IFNULL(SUM(m.cantidad * p.precio_actual), 0)                    AS valorizado_total,
        SUM(CASE WHEN m.tipo = 'INGRESO' THEN 1 ELSE 0 END)             AS total_ingresos,
        SUM(CASE WHEN m.tipo = 'SALIDA'  THEN 1 ELSE 0 END)             AS total_salidas,
        SUM(CASE WHEN m.tipo = 'MERMA'   THEN 1 ELSE 0 END)             AS total_mermas
    FROM movimientos m
    INNER JOIN productos p  ON p.id  = m.producto_id
    INNER JOIN almacenes a  ON a.id  = m.almacen_id
    LEFT  JOIN almacenes ad ON ad.id = m.almacen_destino_id
    WHERE (p_desde IS NULL OR m.fecha >= p_desde)
      AND (p_hasta IS NULL OR m.fecha <= p_hasta)
      AND (IFNULL(p_tipo, '') = '' OR m.tipo = p_tipo)
      AND (p_almacen_id IS NULL OR p_almacen_id = 0
           OR a.id = p_almacen_id OR ad.id = p_almacen_id)
      AND (IFNULL(p_busqueda, '') = ''
           OR p.nombre LIKE v_busqueda
           OR a.nombre LIKE v_busqueda);
END$$

-- ---------------------------------------------------------------------
-- Reporte de Gastos por Producto: indicadores de cabecera
-- ---------------------------------------------------------------------
DROP PROCEDURE IF EXISTS sp_reporte_gastos_resumen$$
CREATE PROCEDURE sp_reporte_gastos_resumen(
    IN p_desde      DATETIME,
    IN p_hasta      DATETIME,
    IN p_producto   VARCHAR(180),
    IN p_almacen_id BIGINT
)
BEGIN
    DECLARE v_producto VARCHAR(190);
    SET v_producto = CONCAT('%', IFNULL(p_producto, ''), '%');

    SELECT
        COUNT(DISTINCT p.id)                         AS productos_distintos,
        IFNULL(SUM(m.cantidad * p.precio_actual), 0) AS gasto_total,
        IFNULL(SUM(m.cantidad), 0)                   AS unidades_totales,
        COUNT(*)                                     AS salidas_registradas
    FROM movimientos m
    INNER JOIN productos p ON p.id = m.producto_id
    INNER JOIN almacenes a ON a.id = m.almacen_id
    WHERE m.tipo = 'SALIDA'
      AND (p_desde IS NULL OR m.fecha >= p_desde)
      AND (p_hasta IS NULL OR m.fecha <= p_hasta)
      AND (IFNULL(p_producto, '') = '' OR p.nombre LIKE v_producto)
      AND (p_almacen_id IS NULL OR p_almacen_id = 0 OR a.id = p_almacen_id);
END$$

-- =====================================================================
--  PUNTO DE VENTA
-- =====================================================================

-- ---------------------------------------------------------------------
-- Clientes
-- ---------------------------------------------------------------------
DROP PROCEDURE IF EXISTS sp_clientes_paginado$$
CREATE PROCEDURE sp_clientes_paginado(
    IN p_busqueda VARCHAR(180),
    IN p_limit    INT,
    IN p_offset   INT
)
BEGIN
    DECLARE v_busqueda VARCHAR(190);
    SET v_busqueda = CONCAT('%', IFNULL(p_busqueda, ''), '%');

    SELECT
        c.id                                AS id,
        c.tipo_documento                    AS tipo_documento,
        c.numero_documento                  AS numero_documento,
        c.nombre                            AS nombre,
        c.direccion                         AS direccion,
        c.telefono                          AS telefono,
        c.correo                            AS correo,
        c.activo                            AS activo,
        (SELECT COUNT(*) FROM pedidos p WHERE p.cliente_id = c.id AND p.estado = 'CERRADO') AS compras,
        (SELECT IFNULL(SUM(p.total), 0) FROM pedidos p WHERE p.cliente_id = c.id AND p.estado = 'CERRADO') AS total_comprado,
        COUNT(*) OVER ()                    AS total_registros
    FROM clientes c
    WHERE IFNULL(p_busqueda, '') = ''
       OR c.nombre           LIKE v_busqueda
       OR c.numero_documento LIKE v_busqueda
       OR c.telefono         LIKE v_busqueda
       OR c.correo           LIKE v_busqueda
    ORDER BY c.id DESC
    LIMIT p_limit OFFSET p_offset;
END$$

-- ---------------------------------------------------------------------
-- Historial de turnos de caja
-- ---------------------------------------------------------------------
DROP PROCEDURE IF EXISTS sp_caja_turnos_paginado$$
CREATE PROCEDURE sp_caja_turnos_paginado(
    IN p_desde  DATETIME,
    IN p_hasta  DATETIME,
    IN p_limit  INT,
    IN p_offset INT
)
BEGIN
    SELECT
        t.id                                AS id,
        t.estado                            AS estado,
        t.fecha_apertura                    AS fecha_apertura,
        t.fecha_cierre                      AS fecha_cierre,
        CONCAT(ua.nombre, ' ', ua.apellido) AS usuario_apertura,
        CONCAT(uc.nombre, ' ', uc.apellido) AS usuario_cierre,
        t.monto_inicial                     AS monto_inicial,
        t.efectivo_esperado                 AS efectivo_esperado,
        t.monto_contado                     AS monto_contado,
        t.diferencia                        AS diferencia,
        (SELECT IFNULL(SUM(pg.monto), 0) FROM pagos pg WHERE pg.caja_turno_id = t.id) AS total_cobrado,
        COUNT(*) OVER ()                    AS total_registros
    FROM caja_turnos t
    INNER JOIN usuarios ua ON ua.id = t.usuario_apertura_id
    LEFT  JOIN usuarios uc ON uc.id = t.usuario_cierre_id
    WHERE (p_desde IS NULL OR t.fecha_apertura >= p_desde)
      AND (p_hasta IS NULL OR t.fecha_apertura <= p_hasta)
    ORDER BY t.id DESC
    LIMIT p_limit OFFSET p_offset;
END$$

-- ---------------------------------------------------------------------
-- Comprobantes emitidos
-- ---------------------------------------------------------------------
DROP PROCEDURE IF EXISTS sp_comprobantes_paginado$$
CREATE PROCEDURE sp_comprobantes_paginado(
    IN p_desde    DATETIME,
    IN p_hasta    DATETIME,
    IN p_tipo     VARCHAR(20),
    IN p_busqueda VARCHAR(180),
    IN p_limit    INT,
    IN p_offset   INT
)
BEGIN
    DECLARE v_busqueda VARCHAR(190);
    SET v_busqueda = CONCAT('%', IFNULL(p_busqueda, ''), '%');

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
    FROM comprobantes c
    WHERE (p_desde IS NULL OR c.fecha_emision >= p_desde)
      AND (p_hasta IS NULL OR c.fecha_emision <= p_hasta)
      AND (IFNULL(p_tipo, '') = '' OR c.tipo = p_tipo)
      AND (IFNULL(p_busqueda, '') = ''
           OR c.numero            LIKE v_busqueda
           OR c.cliente_nombre    LIKE v_busqueda
           OR c.cliente_documento LIKE v_busqueda)
    ORDER BY c.fecha_emision DESC, c.id DESC
    LIMIT p_limit OFFSET p_offset;
END$$

-- =====================================================================
--  RESERVAS, TURNOS Y REPORTES COMERCIALES
-- =====================================================================

-- ---------------------------------------------------------------------
-- Reservas
-- ---------------------------------------------------------------------
DROP PROCEDURE IF EXISTS sp_reservas_paginado$$
CREATE PROCEDURE sp_reservas_paginado(
    IN p_desde    DATETIME,
    IN p_hasta    DATETIME,
    IN p_estado   VARCHAR(20),
    IN p_busqueda VARCHAR(180),
    IN p_limit    INT,
    IN p_offset   INT
)
BEGIN
    DECLARE v_busqueda VARCHAR(190);
    SET v_busqueda = CONCAT('%', IFNULL(p_busqueda, ''), '%');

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
    FROM reservas r
    LEFT JOIN mesas_restaurante m ON m.id = r.mesa_id
    WHERE (p_desde IS NULL OR r.fecha_hora >= p_desde)
      AND (p_hasta IS NULL OR r.fecha_hora <= p_hasta)
      AND (IFNULL(p_estado, '') = '' OR r.estado = p_estado)
      AND (IFNULL(p_busqueda, '') = ''
           OR r.nombre_contacto LIKE v_busqueda
           OR r.telefono        LIKE v_busqueda)
    ORDER BY r.fecha_hora ASC, r.id ASC
    LIMIT p_limit OFFSET p_offset;
END$$

-- ---------------------------------------------------------------------
-- Turnos de trabajo con productividad
-- Cuentas atendidas = pedidos abiertos por el trabajador dentro de su
-- horario real (o programado si aun no marco entrada/salida).
-- ---------------------------------------------------------------------
DROP PROCEDURE IF EXISTS sp_turnos_paginado$$
CREATE PROCEDURE sp_turnos_paginado(
    IN p_desde      DATETIME,
    IN p_hasta      DATETIME,
    IN p_usuario_id BIGINT,
    IN p_limit      INT,
    IN p_offset     INT
)
BEGIN
    SELECT
        t.id                                AS id,
        t.usuario_id                        AS usuario_id,
        CONCAT(u.nombre, ' ', u.apellido)   AS usuario_nombre,
        rl.nombre                           AS rol_nombre,
        t.tipo                              AS tipo,
        t.inicio_programado                 AS inicio_programado,
        t.fin_programado                    AS fin_programado,
        t.entrada_real                      AS entrada_real,
        t.salida_real                       AS salida_real,
        t.estado                            AS estado,
        CASE WHEN t.entrada_real IS NOT NULL
             THEN GREATEST(TIMESTAMPDIFF(MINUTE, t.inicio_programado, t.entrada_real), 0)
             ELSE NULL END                  AS minutos_tardanza,
        (SELECT COUNT(*) FROM pedidos p
          WHERE p.mozo_id = t.usuario_id AND p.estado = 'CERRADO'
            AND p.fecha_apertura >= COALESCE(t.entrada_real, t.inicio_programado)
            AND p.fecha_apertura <= COALESCE(t.salida_real, t.fin_programado)) AS cuentas_atendidas,
        (SELECT IFNULL(SUM(p.total), 0) FROM pedidos p
          WHERE p.mozo_id = t.usuario_id AND p.estado = 'CERRADO'
            AND p.fecha_apertura >= COALESCE(t.entrada_real, t.inicio_programado)
            AND p.fecha_apertura <= COALESCE(t.salida_real, t.fin_programado)) AS total_vendido,
        COUNT(*) OVER ()                    AS total_registros
    FROM turnos_trabajo t
    INNER JOIN usuarios u  ON u.id  = t.usuario_id
    LEFT  JOIN roles    rl ON rl.id = u.rol_id
    WHERE (p_desde IS NULL OR t.inicio_programado >= p_desde)
      AND (p_hasta IS NULL OR t.inicio_programado <= p_hasta)
      AND (p_usuario_id IS NULL OR p_usuario_id = 0 OR t.usuario_id = p_usuario_id)
    ORDER BY t.inicio_programado DESC, t.id DESC
    LIMIT p_limit OFFSET p_offset;
END$$

-- ---------------------------------------------------------------------
-- Reporte: cobros por medio de pago
-- ---------------------------------------------------------------------
DROP PROCEDURE IF EXISTS sp_reporte_pagos_paginado$$
CREATE PROCEDURE sp_reporte_pagos_paginado(
    IN p_desde    DATETIME,
    IN p_hasta    DATETIME,
    IN p_busqueda VARCHAR(180),
    IN p_limit    INT,
    IN p_offset   INT
)
BEGIN
    DECLARE v_busqueda VARCHAR(190);
    SET v_busqueda = CONCAT('%', IFNULL(p_busqueda, ''), '%');

    SELECT
        DATE(pg.fecha)                      AS dia,
        pg.metodo                           AS metodo,
        COUNT(*)                            AS operaciones,
        SUM(pg.monto)                       AS monto,
        COUNT(*) OVER ()                    AS total_registros
    FROM pagos pg
    WHERE (p_desde IS NULL OR pg.fecha >= p_desde)
      AND (p_hasta IS NULL OR pg.fecha <= p_hasta)
      AND (IFNULL(p_busqueda, '') = '' OR pg.metodo LIKE v_busqueda)
    GROUP BY DATE(pg.fecha), pg.metodo
    ORDER BY dia DESC, monto DESC
    LIMIT p_limit OFFSET p_offset;
END$$

DROP PROCEDURE IF EXISTS sp_reporte_pagos_resumen$$
CREATE PROCEDURE sp_reporte_pagos_resumen(
    IN p_desde DATETIME,
    IN p_hasta DATETIME
)
BEGIN
    SELECT
        IFNULL(SUM(pg.monto), 0)                                          AS total_cobrado,
        COUNT(DISTINCT pg.pedido_id)                                      AS cuentas,
        IFNULL(SUM(CASE WHEN pg.metodo = 'EFECTIVO' THEN pg.monto END), 0) AS efectivo,
        IFNULL(SUM(CASE WHEN pg.metodo <> 'EFECTIVO' THEN pg.monto END), 0) AS digital
    FROM pagos pg
    WHERE (p_desde IS NULL OR pg.fecha >= p_desde)
      AND (p_hasta IS NULL OR pg.fecha <= p_hasta);
END$$

-- =====================================================================
--  SISTEMA
-- =====================================================================

-- ---------------------------------------------------------------------
-- Auditoria de cambios
-- ---------------------------------------------------------------------
DROP PROCEDURE IF EXISTS sp_auditoria_paginado$$
CREATE PROCEDURE sp_auditoria_paginado(
    IN p_desde    DATETIME,
    IN p_hasta    DATETIME,
    IN p_accion   VARCHAR(20),
    IN p_busqueda VARCHAR(180),
    IN p_limit    INT,
    IN p_offset   INT
)
BEGIN
    DECLARE v_busqueda VARCHAR(190);
    SET v_busqueda = CONCAT('%', IFNULL(p_busqueda, ''), '%');

    SELECT
        a.id                                AS id,
        a.fecha                             AS fecha,
        a.tabla                             AS tabla,
        a.entidad                           AS entidad,
        a.registro_id                       AS registro_id,
        a.accion                            AS accion,
        a.usuario_id                        AS usuario_id,
        TRIM(CONCAT(IFNULL(u.nombre, ''), ' ', IFNULL(u.apellido, ''))) AS usuario_nombre,
        a.campos_modificados                AS campos_modificados,
        a.ip                                AS ip,
        COUNT(*) OVER ()                    AS total_registros
    FROM auditoria_log a
    LEFT JOIN usuarios u ON u.id = a.usuario_id
    WHERE (p_desde IS NULL OR a.fecha >= p_desde)
      AND (p_hasta IS NULL OR a.fecha <= p_hasta)
      AND (IFNULL(p_accion, '') = '' OR a.accion = p_accion)
      AND (IFNULL(p_busqueda, '') = ''
           OR a.tabla              LIKE v_busqueda
           OR a.registro_id        LIKE v_busqueda
           OR a.campos_modificados LIKE v_busqueda
           OR u.nombre             LIKE v_busqueda
           OR u.apellido           LIKE v_busqueda
           OR u.username           LIKE v_busqueda)
    ORDER BY a.fecha DESC, a.id DESC
    LIMIT p_limit OFFSET p_offset;
END$$

DELIMITER ;



