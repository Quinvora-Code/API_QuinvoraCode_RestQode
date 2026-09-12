-- =====================================================================
--  V7 - Unidades de medida, conversiones, historial de precios y
--       productos por proveedor
-- ---------------------------------------------------------------------
--  * unidades_medida ....... catalogo cerrado (antes era texto libre:
--                            "KG", "Kg", "kilo" contaban como distintos).
--  * conversiones_unidad ... factores entre unidades. Si producto_id es
--                            NULL la conversion es general (KG -> G);
--                            si tiene producto es propia de ese insumo
--                            (1 CAJA de gaseosa = 12 UND).
--  * producto_precio_historial .. cada cambio de precio con su origen.
--  * proveedor_producto .... que vende cada proveedor y a que precio.
--  * ordenes_compra.proveedor_id .. proveedor de la compra (opcional).
-- =====================================================================

CREATE TABLE unidades_medida (
    id                       BIGINT      NOT NULL AUTO_INCREMENT,
    codigo                   VARCHAR(20) NOT NULL,
    nombre                   VARCHAR(60) NOT NULL,
    tipo                     ENUM('MASA','VOLUMEN','UNIDAD','LONGITUD','OTRO') NOT NULL DEFAULT 'UNIDAD',
    activo                   BIT(1)      NOT NULL DEFAULT b'1',
    fecha_creacion           DATETIME(6) NULL,
    fecha_actualizacion      DATETIME(6) NULL,
    usuario_creacion_id      BIGINT      NULL,
    usuario_actualizacion_id BIGINT      NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_unidades_codigo (codigo)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

INSERT INTO unidades_medida (codigo, nombre, tipo, fecha_creacion) VALUES
('KG',     'Kilogramo', 'MASA',    NOW(6)),
('G',      'Gramo',     'MASA',    NOW(6)),
('LTS',    'Litro',     'VOLUMEN', NOW(6)),
('ML',     'Mililitro', 'VOLUMEN', NOW(6)),
('UND',    'Unidad',    'UNIDAD',  NOW(6)),
('PORC',   'Porcion',   'UNIDAD',  NOW(6)),
('BOTELLA','Botella',   'UNIDAD',  NOW(6)),
('CAJA',   'Caja',      'UNIDAD',  NOW(6)),
('PAQ',    'Paquete',   'UNIDAD',  NOW(6));

-- Cualquier unidad escrita a mano que no este en el catalogo se agrega tal cual
INSERT INTO unidades_medida (codigo, nombre, tipo, fecha_creacion)
SELECT DISTINCT UPPER(TRIM(p.unidad_medida)), UPPER(TRIM(p.unidad_medida)), 'OTRO', NOW(6)
FROM productos p
WHERE p.unidad_medida IS NOT NULL AND TRIM(p.unidad_medida) <> ''
  AND UPPER(TRIM(p.unidad_medida)) NOT IN (SELECT codigo FROM unidades_medida);

CREATE TABLE conversiones_unidad (
    id                       BIGINT        NOT NULL AUTO_INCREMENT,
    unidad_origen_id         BIGINT        NOT NULL,
    unidad_destino_id        BIGINT        NOT NULL,
    factor                   DECIMAL(18,6) NOT NULL COMMENT '1 origen = factor destino',
    producto_id              BIGINT        NULL,
    fecha_creacion           DATETIME(6)   NULL,
    fecha_actualizacion      DATETIME(6)   NULL,
    usuario_creacion_id      BIGINT        NULL,
    usuario_actualizacion_id BIGINT        NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_conversion (unidad_origen_id, unidad_destino_id, producto_id),
    CONSTRAINT fk_conversion_origen   FOREIGN KEY (unidad_origen_id)  REFERENCES unidades_medida (id),
    CONSTRAINT fk_conversion_destino  FOREIGN KEY (unidad_destino_id) REFERENCES unidades_medida (id),
    CONSTRAINT fk_conversion_producto FOREIGN KEY (producto_id)       REFERENCES productos (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

INSERT INTO conversiones_unidad (unidad_origen_id, unidad_destino_id, factor, fecha_creacion)
SELECT o.id, d.id, 1000, NOW(6) FROM unidades_medida o, unidades_medida d WHERE o.codigo = 'KG'  AND d.codigo = 'G';
INSERT INTO conversiones_unidad (unidad_origen_id, unidad_destino_id, factor, fecha_creacion)
SELECT o.id, d.id, 1000, NOW(6) FROM unidades_medida o, unidades_medida d WHERE o.codigo = 'LTS' AND d.codigo = 'ML';

-- Productos: la unidad pasa a ser llave foranea ------------------------
-- unidad_medida (texto) se conserva como codigo desnormalizado para los
-- listados y reportes; la fuente de verdad es unidad_medida_id.
ALTER TABLE productos ADD COLUMN unidad_medida_id BIGINT NULL AFTER unidad_medida,
    ADD CONSTRAINT fk_productos_unidad FOREIGN KEY (unidad_medida_id) REFERENCES unidades_medida (id);

UPDATE productos p
JOIN unidades_medida u ON u.codigo = UPPER(TRIM(p.unidad_medida))
SET p.unidad_medida_id = u.id, p.unidad_medida = u.codigo;

-- Historial de precios --------------------------------------------------
CREATE TABLE producto_precio_historial (
    id                       BIGINT        NOT NULL AUTO_INCREMENT,
    producto_id              BIGINT        NOT NULL,
    precio_anterior          DECIMAL(14,4) NULL,
    precio_nuevo             DECIMAL(14,4) NOT NULL,
    origen                   ENUM('MANUAL','ORDEN_COMPRA','CARGA_INICIAL') NOT NULL,
    referencia_id            BIGINT        NULL,
    fecha                    DATETIME(6)   NOT NULL,
    fecha_creacion           DATETIME(6)   NULL,
    fecha_actualizacion      DATETIME(6)   NULL,
    usuario_creacion_id      BIGINT        NULL,
    usuario_actualizacion_id BIGINT        NULL,
    PRIMARY KEY (id),
    KEY idx_precio_historial_producto (producto_id, fecha),
    CONSTRAINT fk_precio_historial_producto FOREIGN KEY (producto_id) REFERENCES productos (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Punto de partida: el precio vigente de cada producto
INSERT INTO producto_precio_historial (producto_id, precio_anterior, precio_nuevo, origen, fecha, fecha_creacion)
SELECT id, NULL, precio_actual, 'CARGA_INICIAL', NOW(6), NOW(6) FROM productos;

-- Productos por proveedor -----------------------------------------------
CREATE TABLE proveedor_producto (
    id                       BIGINT        NOT NULL AUTO_INCREMENT,
    proveedor_id             BIGINT        NOT NULL,
    producto_id              BIGINT        NOT NULL,
    precio_referencial       DECIMAL(14,4) NULL,
    tiempo_entrega_dias      INT           NULL,
    codigo_proveedor         VARCHAR(50)   NULL COMMENT 'Codigo con el que el proveedor identifica el producto',
    preferido                BIT(1)        NOT NULL DEFAULT b'0',
    activo                   BIT(1)        NOT NULL DEFAULT b'1',
    fecha_creacion           DATETIME(6)   NULL,
    fecha_actualizacion      DATETIME(6)   NULL,
    usuario_creacion_id      BIGINT        NULL,
    usuario_actualizacion_id BIGINT        NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_proveedor_producto (proveedor_id, producto_id),
    CONSTRAINT fk_prov_prod_proveedor FOREIGN KEY (proveedor_id) REFERENCES proveedores (id),
    CONSTRAINT fk_prov_prod_producto  FOREIGN KEY (producto_id)  REFERENCES productos (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Se parte de los proveedores que ya estaban asignados en el stock
INSERT INTO proveedor_producto (proveedor_id, producto_id, precio_referencial, preferido, fecha_creacion)
SELECT s.proveedor_id, s.producto_id, MAX(p.precio_actual), b'1', NOW(6)
FROM stock s
JOIN productos p ON p.id = s.producto_id
WHERE s.proveedor_id IS NOT NULL
GROUP BY s.proveedor_id, s.producto_id;

-- Proveedor en la orden de compra (opcional) ----------------------------
ALTER TABLE ordenes_compra ADD COLUMN proveedor_id BIGINT NULL,
    ADD CONSTRAINT fk_ordenes_proveedor FOREIGN KEY (proveedor_id) REFERENCES proveedores (id);
