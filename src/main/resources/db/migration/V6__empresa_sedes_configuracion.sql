-- =====================================================================
--  V6 - Empresa, sedes y configuracion del sistema
-- ---------------------------------------------------------------------
--  * empresa ........ datos legales que salen en los comprobantes.
--  * sedes .......... cada restaurante/sucursal. Hoy existe una sola,
--                     pero almacenes, locales y mesas ya quedan ligados a
--                     su sede para poder abrir mas sin rehacer la base.
--  * configuracion .. parametros clave-valor que antes estaban fijos en
--                     el codigo (IGV, minutos del KDS, bloqueo de login...).
-- =====================================================================

CREATE TABLE empresa (
    id                       BIGINT       NOT NULL AUTO_INCREMENT,
    razon_social             VARCHAR(150) NOT NULL,
    nombre_comercial         VARCHAR(150) NULL,
    ruc                      VARCHAR(11)  NULL,
    direccion                VARCHAR(200) NULL,
    telefono                 VARCHAR(30)  NULL,
    correo                   VARCHAR(120) NULL,
    moneda                   CHAR(3)      NOT NULL DEFAULT 'PEN',
    fecha_creacion           DATETIME(6)  NULL,
    fecha_actualizacion      DATETIME(6)  NULL,
    usuario_creacion_id      BIGINT       NULL,
    usuario_actualizacion_id BIGINT       NULL,
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

INSERT INTO empresa (id, razon_social, nombre_comercial, moneda, fecha_creacion)
VALUES (1, 'Loloyta', 'Loloyta', 'PEN', NOW(6));

CREATE TABLE sedes (
    id                       BIGINT       NOT NULL AUTO_INCREMENT,
    empresa_id               BIGINT       NOT NULL,
    nombre                   VARCHAR(100) NOT NULL,
    direccion                VARCHAR(200) NULL,
    telefono                 VARCHAR(30)  NULL,
    activo                   BIT(1)       NOT NULL DEFAULT b'1',
    fecha_creacion           DATETIME(6)  NULL,
    fecha_actualizacion      DATETIME(6)  NULL,
    usuario_creacion_id      BIGINT       NULL,
    usuario_actualizacion_id BIGINT       NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_sedes_empresa FOREIGN KEY (empresa_id) REFERENCES empresa (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

INSERT INTO sedes (id, empresa_id, nombre, activo, fecha_creacion)
VALUES (1, 1, 'Sede Principal', b'1', NOW(6));

-- Todo lo existente pertenece a la sede principal ---------------------
ALTER TABLE almacenes ADD COLUMN sede_id BIGINT NULL,
    ADD CONSTRAINT fk_almacenes_sede FOREIGN KEY (sede_id) REFERENCES sedes (id);
ALTER TABLE locales ADD COLUMN sede_id BIGINT NULL,
    ADD CONSTRAINT fk_locales_sede FOREIGN KEY (sede_id) REFERENCES sedes (id);
ALTER TABLE mesas_restaurante ADD COLUMN sede_id BIGINT NULL,
    ADD CONSTRAINT fk_mesas_sede FOREIGN KEY (sede_id) REFERENCES sedes (id);

UPDATE almacenes         SET sede_id = 1;
UPDATE locales           SET sede_id = 1;
UPDATE mesas_restaurante SET sede_id = 1;

-- Parametros del sistema ----------------------------------------------
CREATE TABLE configuracion (
    clave                    VARCHAR(80)  NOT NULL,
    valor                    VARCHAR(500) NULL,
    tipo                     ENUM('TEXTO','NUMERO','BOOLEANO') NOT NULL DEFAULT 'TEXTO',
    grupo                    VARCHAR(40)  NOT NULL,
    descripcion              VARCHAR(250) NULL,
    editable                 BIT(1)       NOT NULL DEFAULT b'1',
    fecha_creacion           DATETIME(6)  NULL,
    fecha_actualizacion      DATETIME(6)  NULL,
    usuario_creacion_id      BIGINT       NULL,
    usuario_actualizacion_id BIGINT       NULL,
    PRIMARY KEY (clave)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

INSERT INTO configuracion (clave, valor, tipo, grupo, descripcion, fecha_creacion) VALUES
('general.igv_porcentaje',             '18',    'NUMERO',   'GENERAL',     'Porcentaje de IGV aplicado a los comprobantes', NOW(6)),
('general.sede_principal_id',          '1',     'NUMERO',   'GENERAL',     'Sede asignada por defecto a los registros nuevos', NOW(6)),
('kds.minutos_alerta',                 '15',    'NUMERO',   'COCINA',      'Minutos de espera para pintar un pedido en amarillo', NOW(6)),
('kds.minutos_critico',                '30',    'NUMERO',   'COCINA',      'Minutos de espera para pintar un pedido en rojo', NOW(6)),
('inventario.descontar_por_receta',    'false', 'BOOLEANO', 'INVENTARIO',  'Al cobrar un pedido, descontar del almacen los insumos de cada receta', NOW(6)),
('inventario.almacen_restaurante_id',  '',      'NUMERO',   'INVENTARIO',  'Almacen del que se descuentan los insumos de las recetas', NOW(6)),
('inventario.dias_alerta_vencimiento', '7',     'NUMERO',   'INVENTARIO',  'Dias de anticipacion para avisar lotes por vencer', NOW(6)),
('caja.requerir_turno_abierto',        'false', 'BOOLEANO', 'CAJA',        'Exigir un turno de caja abierto para poder cobrar', NOW(6)),
('seguridad.max_intentos_login',       '5',     'NUMERO',   'SEGURIDAD',   'Intentos fallidos antes de bloquear la cuenta', NOW(6)),
('seguridad.minutos_bloqueo',          '15',    'NUMERO',   'SEGURIDAD',   'Minutos que la cuenta permanece bloqueada', NOW(6)),
('comprobantes.tipo_por_defecto',      'TICKET','TEXTO',    'COMPROBANTES','Comprobante sugerido al cobrar: TICKET, BOLETA o FACTURA', NOW(6));
