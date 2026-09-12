-- =====================================================================
--  V8 - Punto de venta: clientes, caja, pedidos, pagos y comprobantes
-- ---------------------------------------------------------------------
--  Reemplaza el modelo anterior, donde:
--    * "cocina" guardaba los platillos sueltos de cada mesa y se BORRABA
--      al cobrar, y
--    * "venta" guardaba lineas sueltas sin saber a que cobro pertenecian,
--      como se pago ni con que comprobante.
--
--  Modelo nuevo:
--    pedidos ........... la cuenta de la mesa (cabecera). Nunca se borra.
--    pedido_detalle .... cada platillo; el panel de cocina lee de aqui.
--    pagos ............. uno o varios pagos por cuenta (efectivo + yape...).
--    comprobantes ...... ticket / boleta / factura con serie y correlativo.
--    caja_turnos ....... apertura y cierre de caja con arqueo.
--
--  Los datos existentes se migran y las tablas antiguas se renombran a
--  *_legacy (no se borran) por si hiciera falta consultarlas.
-- =====================================================================

-- ---------------------------------------------------------------------
-- Clientes
-- ---------------------------------------------------------------------
CREATE TABLE clientes (
    id                       BIGINT       NOT NULL AUTO_INCREMENT,
    tipo_documento           ENUM('SIN_DOCUMENTO','DNI','RUC','CE','PASAPORTE') NOT NULL DEFAULT 'SIN_DOCUMENTO',
    numero_documento         VARCHAR(15)  NULL,
    nombre                   VARCHAR(150) NOT NULL,
    direccion                VARCHAR(200) NULL,
    telefono                 VARCHAR(30)  NULL,
    correo                   VARCHAR(120) NULL,
    activo                   BIT(1)       NOT NULL DEFAULT b'1',
    fecha_creacion           DATETIME(6)  NULL,
    fecha_actualizacion      DATETIME(6)  NULL,
    usuario_creacion_id      BIGINT       NULL,
    usuario_actualizacion_id BIGINT       NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_clientes_documento (tipo_documento, numero_documento),
    KEY idx_clientes_nombre (nombre)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

INSERT INTO clientes (id, tipo_documento, numero_documento, nombre, fecha_creacion)
VALUES (1, 'SIN_DOCUMENTO', NULL, 'CLIENTES VARIOS', NOW(6));

-- ---------------------------------------------------------------------
-- Caja
-- ---------------------------------------------------------------------
CREATE TABLE caja_turnos (
    id                       BIGINT        NOT NULL AUTO_INCREMENT,
    sede_id                  BIGINT        NOT NULL,
    usuario_apertura_id      BIGINT        NOT NULL,
    usuario_cierre_id        BIGINT        NULL,
    fecha_apertura           DATETIME(6)   NOT NULL,
    fecha_cierre             DATETIME(6)   NULL,
    monto_inicial            DECIMAL(12,2) NOT NULL DEFAULT 0,
    efectivo_esperado        DECIMAL(12,2) NULL COMMENT 'Calculado al cerrar: inicial + cobros en efectivo + ingresos - egresos',
    monto_contado            DECIMAL(12,2) NULL COMMENT 'Lo que el cajero conto fisicamente',
    diferencia               DECIMAL(12,2) NULL COMMENT 'contado - esperado',
    estado                   ENUM('ABIERTA','CERRADA') NOT NULL DEFAULT 'ABIERTA',
    observacion              VARCHAR(250)  NULL,
    fecha_creacion           DATETIME(6)   NULL,
    fecha_actualizacion      DATETIME(6)   NULL,
    usuario_creacion_id      BIGINT        NULL,
    usuario_actualizacion_id BIGINT        NULL,
    PRIMARY KEY (id),
    KEY idx_caja_sede_estado (sede_id, estado),
    CONSTRAINT fk_caja_sede             FOREIGN KEY (sede_id)             REFERENCES sedes (id),
    CONSTRAINT fk_caja_usuario_apertura FOREIGN KEY (usuario_apertura_id) REFERENCES usuarios (id),
    CONSTRAINT fk_caja_usuario_cierre   FOREIGN KEY (usuario_cierre_id)   REFERENCES usuarios (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE caja_movimientos (
    id                       BIGINT        NOT NULL AUTO_INCREMENT,
    caja_turno_id            BIGINT        NOT NULL,
    tipo                     ENUM('INGRESO','EGRESO') NOT NULL,
    concepto                 VARCHAR(150)  NOT NULL,
    monto                    DECIMAL(12,2) NOT NULL,
    usuario_id               BIGINT        NULL,
    fecha                    DATETIME(6)   NOT NULL,
    fecha_creacion           DATETIME(6)   NULL,
    fecha_actualizacion      DATETIME(6)   NULL,
    usuario_creacion_id      BIGINT        NULL,
    usuario_actualizacion_id BIGINT        NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_caja_mov_turno   FOREIGN KEY (caja_turno_id) REFERENCES caja_turnos (id),
    CONSTRAINT fk_caja_mov_usuario FOREIGN KEY (usuario_id)    REFERENCES usuarios (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ---------------------------------------------------------------------
-- Pedidos
-- ---------------------------------------------------------------------
CREATE TABLE pedidos (
    id                       BIGINT        NOT NULL AUTO_INCREMENT,
    sede_id                  BIGINT        NOT NULL,
    mesa_id                  BIGINT        NULL COMMENT 'NULL para pedidos para llevar o delivery',
    mozo_id                  BIGINT        NULL,
    cliente_id               BIGINT        NULL,
    tipo                     ENUM('MESA','PARA_LLEVAR','DELIVERY') NOT NULL DEFAULT 'MESA',
    estado                   ENUM('ABIERTO','CERRADO','ANULADO') NOT NULL DEFAULT 'ABIERTO',
    fecha_apertura           DATETIME(6)   NOT NULL,
    fecha_cierre             DATETIME(6)   NULL,
    subtotal                 DECIMAL(12,2) NOT NULL DEFAULT 0,
    descuento                DECIMAL(12,2) NOT NULL DEFAULT 0,
    total                    DECIMAL(12,2) NOT NULL DEFAULT 0,
    observacion              VARCHAR(250)  NULL,
    motivo_anulacion         VARCHAR(250)  NULL,
    fecha_creacion           DATETIME(6)   NULL,
    fecha_actualizacion      DATETIME(6)   NULL,
    usuario_creacion_id      BIGINT        NULL,
    usuario_actualizacion_id BIGINT        NULL,
    legacy_clave             VARCHAR(60)   NULL,
    PRIMARY KEY (id),
    KEY idx_pedidos_estado_fecha (estado, fecha_apertura),
    KEY idx_pedidos_mesa_estado  (mesa_id, estado),
    KEY idx_pedidos_mozo_fecha   (mozo_id, fecha_apertura),
    CONSTRAINT fk_pedidos_sede    FOREIGN KEY (sede_id)    REFERENCES sedes (id),
    CONSTRAINT fk_pedidos_mesa    FOREIGN KEY (mesa_id)    REFERENCES mesas_restaurante (id),
    CONSTRAINT fk_pedidos_mozo    FOREIGN KEY (mozo_id)    REFERENCES usuarios (id),
    CONSTRAINT fk_pedidos_cliente FOREIGN KEY (cliente_id) REFERENCES clientes (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE pedido_detalle (
    id                       BIGINT        NOT NULL AUTO_INCREMENT,
    pedido_id                BIGINT        NOT NULL,
    carta_id                 BIGINT        NULL,
    nombre                   VARCHAR(150)  NOT NULL COMMENT 'Copia del nombre al momento del pedido',
    nota                     VARCHAR(250)  NULL COMMENT 'Indicacion del comensal: sin aji, sin cebolla...',
    cantidad                 DECIMAL(10,2) NOT NULL DEFAULT 1,
    precio_unitario          DECIMAL(12,2) NOT NULL COMMENT 'Copia del precio al momento del pedido',
    subtotal                 DECIMAL(12,2) NOT NULL,
    estado_cocina            ENUM('RECIBIDO','PREPARANDO','LISTO') NOT NULL DEFAULT 'RECIBIDO',
    fecha_envio              DATETIME(6)   NULL COMMENT 'Inicio del contador de espera',
    fecha_listo              DATETIME(6)   NULL COMMENT 'Entrega: congela el contador',
    anulado                  BIT(1)        NOT NULL DEFAULT b'0',
    fecha_creacion           DATETIME(6)   NULL,
    fecha_actualizacion      DATETIME(6)   NULL,
    usuario_creacion_id      BIGINT        NULL,
    usuario_actualizacion_id BIGINT        NULL,
    PRIMARY KEY (id),
    KEY idx_detalle_cocina (estado_cocina, fecha_envio),
    CONSTRAINT fk_detalle_pedido FOREIGN KEY (pedido_id) REFERENCES pedidos (id),
    CONSTRAINT fk_detalle_carta  FOREIGN KEY (carta_id)  REFERENCES carta (carta_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ---------------------------------------------------------------------
-- Pagos
-- ---------------------------------------------------------------------
CREATE TABLE pagos (
    id                       BIGINT        NOT NULL AUTO_INCREMENT,
    pedido_id                BIGINT        NOT NULL,
    metodo                   ENUM('EFECTIVO','TARJETA','TRANSFERENCIA','YAPE','PLIN','CREDITO') NOT NULL,
    monto                    DECIMAL(12,2) NOT NULL COMMENT 'Parte de la cuenta que cubre este pago',
    monto_recibido           DECIMAL(12,2) NULL COMMENT 'Solo efectivo: lo que entrego el cliente',
    vuelto                   DECIMAL(12,2) NULL,
    referencia               VARCHAR(100)  NULL COMMENT 'Numero de operacion de tarjeta, yape, etc.',
    caja_turno_id            BIGINT        NULL,
    usuario_id               BIGINT        NULL,
    fecha                    DATETIME(6)   NOT NULL,
    fecha_creacion           DATETIME(6)   NULL,
    fecha_actualizacion      DATETIME(6)   NULL,
    usuario_creacion_id      BIGINT        NULL,
    usuario_actualizacion_id BIGINT        NULL,
    PRIMARY KEY (id),
    KEY idx_pagos_fecha_metodo (fecha, metodo),
    CONSTRAINT fk_pagos_pedido  FOREIGN KEY (pedido_id)     REFERENCES pedidos (id),
    CONSTRAINT fk_pagos_caja    FOREIGN KEY (caja_turno_id) REFERENCES caja_turnos (id),
    CONSTRAINT fk_pagos_usuario FOREIGN KEY (usuario_id)    REFERENCES usuarios (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ---------------------------------------------------------------------
-- Comprobantes
-- ---------------------------------------------------------------------
CREATE TABLE series_comprobante (
    id                       BIGINT      NOT NULL AUTO_INCREMENT,
    sede_id                  BIGINT      NOT NULL,
    tipo                     ENUM('TICKET','BOLETA','FACTURA') NOT NULL,
    serie                    VARCHAR(4)  NOT NULL,
    ultimo_correlativo       INT         NOT NULL DEFAULT 0,
    activo                   BIT(1)      NOT NULL DEFAULT b'1',
    fecha_creacion           DATETIME(6) NULL,
    fecha_actualizacion      DATETIME(6) NULL,
    usuario_creacion_id      BIGINT      NULL,
    usuario_actualizacion_id BIGINT      NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_series_serie (serie),
    CONSTRAINT fk_series_sede FOREIGN KEY (sede_id) REFERENCES sedes (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

INSERT INTO series_comprobante (sede_id, tipo, serie, fecha_creacion) VALUES
(1, 'TICKET',  'T001', NOW(6)),
(1, 'BOLETA',  'B001', NOW(6)),
(1, 'FACTURA', 'F001', NOW(6));

CREATE TABLE comprobantes (
    id                       BIGINT        NOT NULL AUTO_INCREMENT,
    pedido_id                BIGINT        NOT NULL,
    serie_id                 BIGINT        NOT NULL,
    tipo                     ENUM('TICKET','BOLETA','FACTURA') NOT NULL,
    serie                    VARCHAR(4)    NOT NULL,
    correlativo              INT           NOT NULL,
    numero                   VARCHAR(20)   NOT NULL COMMENT 'Serie-correlativo. Ej.: B001-00000125',
    cliente_id               BIGINT        NULL,
    cliente_tipo_documento   VARCHAR(20)   NULL,
    cliente_documento        VARCHAR(15)   NULL,
    cliente_nombre           VARCHAR(150)  NULL,
    cliente_direccion        VARCHAR(200)  NULL,
    igv_porcentaje           DECIMAL(5,2)  NOT NULL,
    op_gravada               DECIMAL(12,2) NOT NULL COMMENT 'Base imponible',
    igv                      DECIMAL(12,2) NOT NULL,
    total                    DECIMAL(12,2) NOT NULL,
    estado                   ENUM('EMITIDO','ANULADO') NOT NULL DEFAULT 'EMITIDO',
    estado_sunat             ENUM('NO_APLICA','PENDIENTE','ACEPTADO','RECHAZADO') NOT NULL DEFAULT 'PENDIENTE',
    fecha_emision            DATETIME(6)   NOT NULL,
    motivo_anulacion         VARCHAR(250)  NULL,
    fecha_creacion           DATETIME(6)   NULL,
    fecha_actualizacion      DATETIME(6)   NULL,
    usuario_creacion_id      BIGINT        NULL,
    usuario_actualizacion_id BIGINT        NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_comprobantes_numero (numero),
    KEY idx_comprobantes_fecha (fecha_emision),
    CONSTRAINT fk_comprobantes_pedido  FOREIGN KEY (pedido_id)  REFERENCES pedidos (id),
    CONSTRAINT fk_comprobantes_serie   FOREIGN KEY (serie_id)   REFERENCES series_comprobante (id),
    CONSTRAINT fk_comprobantes_cliente FOREIGN KEY (cliente_id) REFERENCES clientes (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- =====================================================================
--  MIGRACION DE DATOS EXISTENTES
-- =====================================================================

-- 1) Ventas historicas -> pedidos CERRADOS ------------------------------
--    Una cuenta se reconoce por mesa + minuto de registro: el cobro anterior
--    grababa todas sus lineas en el mismo instante.
INSERT INTO pedidos (sede_id, mesa_id, tipo, estado, fecha_apertura, fecha_cierre,
                     subtotal, descuento, total, observacion, legacy_clave, fecha_creacion)
SELECT 1, m.id, 'MESA', 'CERRADO', g.f_ini, g.f_fin, g.total, 0, g.total,
       'Migrado desde el registro de ventas anterior', g.clave, g.f_ini
FROM (
    SELECT CONCAT('V-', COALESCE(v.numero_mesa, 0), '-', DATE_FORMAT(COALESCE(v.fecha, NOW(6)), '%Y%m%d%H%i')) AS clave,
           MAX(v.numero_mesa)              AS numero_mesa,
           MIN(COALESCE(v.fecha, NOW(6)))  AS f_ini,
           MAX(COALESCE(v.fecha, NOW(6)))  AS f_fin,
           COALESCE(SUM(v.precio), 0)      AS total
    FROM venta v
    GROUP BY clave
) g
LEFT JOIN mesas_restaurante m ON m.numero = g.numero_mesa;

INSERT INTO pedido_detalle (pedido_id, carta_id, nombre, nota, cantidad, precio_unitario, subtotal,
                            estado_cocina, fecha_envio, fecha_listo, anulado, fecha_creacion)
SELECT p.id,
       (SELECT MIN(k.carta_id) FROM carta k WHERE k.nombre = v.nombre),
       COALESCE(v.nombre, '(sin nombre)'), NULLIF(TRIM(v.detalle), ''),
       1, COALESCE(v.precio, 0), COALESCE(v.precio, 0),
       'LISTO', v.fecha, v.fecha, b'0', COALESCE(v.fecha, NOW(6))
FROM venta v
JOIN pedidos p ON p.legacy_clave = CONCAT('V-', COALESCE(v.numero_mesa, 0), '-', DATE_FORMAT(COALESCE(v.fecha, NOW(6)), '%Y%m%d%H%i'));

INSERT INTO pagos (pedido_id, metodo, monto, referencia, fecha, fecha_creacion)
SELECT id, 'EFECTIVO', total, 'Migrado: metodo no registrado', fecha_cierre, fecha_cierre
FROM pedidos
WHERE legacy_clave LIKE 'V-%';

-- 2) Comandas abiertas en cocina -> pedidos ABIERTOS --------------------
INSERT INTO pedidos (sede_id, mesa_id, tipo, estado, fecha_apertura, subtotal, descuento, total,
                     legacy_clave, fecha_creacion)
SELECT 1, m.id, 'MESA', 'ABIERTO',
       MIN(COALESCE(c.fecha_envio, NOW(6))),
       COALESCE(SUM(c.precio), 0), 0, COALESCE(SUM(c.precio), 0),
       CONCAT('C-', c.numero_mesa), MIN(COALESCE(c.fecha_envio, NOW(6)))
FROM cocina c
LEFT JOIN mesas_restaurante m ON m.numero = c.numero_mesa
GROUP BY c.numero_mesa, m.id;

INSERT INTO pedido_detalle (pedido_id, carta_id, nombre, nota, cantidad, precio_unitario, subtotal,
                            estado_cocina, fecha_envio, fecha_listo, anulado, fecha_creacion)
SELECT p.id,
       (SELECT MIN(k.carta_id) FROM carta k WHERE k.nombre = c.nombre),
       COALESCE(c.nombre, '(sin nombre)'), NULLIF(TRIM(c.detalle), ''),
       1, c.precio, c.precio,
       COALESCE(c.estado, 'RECIBIDO'), c.fecha_envio, c.fecha_listo, b'0',
       COALESCE(c.fecha_envio, NOW(6))
FROM cocina c
JOIN pedidos p ON p.legacy_clave = CONCAT('C-', c.numero_mesa);

-- 3) Limpieza -------------------------------------------------------------
ALTER TABLE pedidos DROP COLUMN legacy_clave;

RENAME TABLE venta  TO venta_legacy,
             cocina TO cocina_legacy;
