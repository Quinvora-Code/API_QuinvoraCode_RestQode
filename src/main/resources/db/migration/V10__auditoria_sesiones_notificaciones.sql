-- =====================================================================
--  V10 - Auditoria de cambios, sesiones, bloqueo de login y notificaciones
-- ---------------------------------------------------------------------
--  * auditoria_log ........ quien cambio que, cuando, valor anterior y nuevo.
--  * sesiones_usuario ..... sesiones abiertas; un administrador puede cerrarlas.
--  * usuarios.intentos_fallidos / bloqueado_hasta .. bloqueo temporal tras
--      varios intentos fallidos (parametros en configuracion).
--  * notificaciones ....... alertas persistentes (stock bajo, lotes por
--      vencer, pedidos urgentes). Cada una indica el permiso necesario
--      para verla; la lectura se guarda por usuario.
--  * permisos ............. accesos para los modulos nuevos.
-- =====================================================================

CREATE TABLE auditoria_log (
    id                  BIGINT       NOT NULL AUTO_INCREMENT,
    tabla               VARCHAR(60)  NOT NULL,
    entidad             VARCHAR(60)  NOT NULL,
    registro_id         VARCHAR(40)  NULL,
    accion              ENUM('CREAR','ACTUALIZAR','ELIMINAR') NOT NULL,
    usuario_id          BIGINT       NULL,
    campos_modificados  VARCHAR(500) NULL,
    datos_anteriores    JSON         NULL,
    datos_nuevos        JSON         NULL,
    ip                  VARCHAR(45)  NULL,
    fecha               DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    KEY idx_auditoria_registro (tabla, registro_id),
    KEY idx_auditoria_fecha (fecha),
    KEY idx_auditoria_usuario_fecha (usuario_id, fecha)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

ALTER TABLE usuarios
    ADD COLUMN intentos_fallidos INT NOT NULL DEFAULT 0,
    ADD COLUMN bloqueado_hasta DATETIME(6) NULL;

CREATE TABLE sesiones_usuario (
    id               BIGINT       NOT NULL AUTO_INCREMENT,
    usuario_id       BIGINT       NOT NULL,
    session_id       VARCHAR(100) NOT NULL,
    ip               VARCHAR(45)  NULL,
    user_agent       VARCHAR(255) NULL,
    fecha_inicio     DATETIME(6)  NOT NULL,
    ultima_actividad DATETIME(6)  NOT NULL,
    fecha_fin        DATETIME(6)  NULL,
    activa           BIT(1)       NOT NULL DEFAULT b'1',
    motivo_cierre    ENUM('LOGOUT','EXPIRADA','FORZADA') NULL,
    PRIMARY KEY (id),
    KEY idx_sesiones_session (session_id),
    KEY idx_sesiones_activa_usuario (activa, usuario_id),
    CONSTRAINT fk_sesiones_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE notificaciones (
    id                BIGINT       NOT NULL AUTO_INCREMENT,
    tipo              ENUM('STOCK_BAJO','LOTE_POR_VENCER','PEDIDO_URGENTE','STOCK_RECETA_INSUFICIENTE','SISTEMA') NOT NULL,
    nivel             ENUM('INFO','ADVERTENCIA','CRITICO') NOT NULL,
    titulo            VARCHAR(150) NOT NULL,
    mensaje           VARCHAR(500) NOT NULL,
    permiso_requerido VARCHAR(80)  NULL COMMENT 'NULL = visible para todos',
    referencia_tipo   VARCHAR(30)  NULL,
    referencia_id     BIGINT       NULL,
    resuelta          BIT(1)       NOT NULL DEFAULT b'0' COMMENT 'La condicion que la origino ya no se cumple',
    fecha             DATETIME(6)  NOT NULL,
    fecha_resolucion  DATETIME(6)  NULL,
    PRIMARY KEY (id),
    KEY idx_notificaciones_pendientes (resuelta, fecha),
    KEY idx_notificaciones_referencia (tipo, referencia_tipo, referencia_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE notificacion_lectura (
    notificacion_id BIGINT      NOT NULL,
    usuario_id      BIGINT      NOT NULL,
    fecha_lectura   DATETIME(6) NOT NULL,
    PRIMARY KEY (notificacion_id, usuario_id),
    CONSTRAINT fk_lectura_notificacion FOREIGN KEY (notificacion_id) REFERENCES notificaciones (id) ON DELETE CASCADE,
    CONSTRAINT fk_lectura_usuario      FOREIGN KEY (usuario_id)      REFERENCES usuarios (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Permisos de los modulos nuevos --------------------------------------
INSERT IGNORE INTO permisos (accion, activo, codigo, descripcion, modulo, fecha_creacion) VALUES
('VER', b'1', 'CAJA_VER',          'Abrir, operar y cerrar caja; cobrar pedidos', 'Caja',          NOW(6)),
('VER', b'1', 'CLIENTES_VER',      'Gestionar clientes',                          'Clientes',      NOW(6)),
('VER', b'1', 'RESERVAS_VER',      'Gestionar reservas de mesas',                 'Reservas',      NOW(6)),
('VER', b'1', 'TURNOS_VER',        'Programar turnos y registrar asistencia',     'Personal',      NOW(6)),
('VER', b'1', 'UNIDADES_VER',      'Gestionar unidades de medida y conversiones', 'Inventario',    NOW(6)),
('VER', b'1', 'CONFIGURACION_VER', 'Configurar empresa, sedes, series y parametros', 'Sistema',    NOW(6)),
('VER', b'1', 'AUDITORIA_VER',     'Consultar la auditoria de cambios',           'Sistema',       NOW(6)),
('VER', b'1', 'SESIONES_VER',      'Ver y cerrar sesiones activas',               'Sistema',       NOW(6)),
('VER', b'1', 'REPORTES_VER',      'Acceder al centro de reportes',               'Reportes',      NOW(6)),
('VER', b'1', 'GASTOSPRODUCTOS_VER','Ver el reporte de gastos por producto',      'Reportes',      NOW(6)),
('VER', b'1', 'DASHBOARD_VER',     'Ver el panel de inicio',                      'Inicio',        NOW(6));
