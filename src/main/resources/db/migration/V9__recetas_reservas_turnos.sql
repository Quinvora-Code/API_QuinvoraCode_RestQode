-- =====================================================================
--  V9 - Recetas, reservas y turnos de trabajo
-- ---------------------------------------------------------------------
--  * recetas / receta_detalle .. une la carta con los insumos del almacen:
--      que productos y cuanto lleva cada platillo. Permite calcular el
--      costo real de cada plato y, si se activa en configuracion,
--      descontar los insumos al cobrar. La relacion va solo en un sentido
--      (restaurante -> almacen): el almacen no depende de estas tablas.
--  * reservas ................. reservas de mesa por fecha y personas.
--  * turnos_trabajo ........... programacion y asistencia del personal.
-- =====================================================================

CREATE TABLE recetas (
    id                       BIGINT        NOT NULL AUTO_INCREMENT,
    carta_id                 BIGINT        NOT NULL,
    rendimiento              DECIMAL(10,2) NOT NULL DEFAULT 1 COMMENT 'Porciones que produce la receta',
    preparacion              TEXT          NULL,
    activo                   BIT(1)        NOT NULL DEFAULT b'1',
    fecha_creacion           DATETIME(6)   NULL,
    fecha_actualizacion      DATETIME(6)   NULL,
    usuario_creacion_id      BIGINT        NULL,
    usuario_actualizacion_id BIGINT        NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_recetas_carta (carta_id),
    CONSTRAINT fk_recetas_carta FOREIGN KEY (carta_id) REFERENCES carta (carta_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE receta_detalle (
    id                       BIGINT        NOT NULL AUTO_INCREMENT,
    receta_id                BIGINT        NOT NULL,
    producto_id              BIGINT        NOT NULL,
    unidad_medida_id         BIGINT        NOT NULL COMMENT 'Unidad en que se expresa la cantidad (puede diferir de la del producto)',
    cantidad                 DECIMAL(14,3) NOT NULL,
    merma_porcentaje         DECIMAL(5,2)  NOT NULL DEFAULT 0 COMMENT 'Desperdicio esperado al preparar',
    fecha_creacion           DATETIME(6)   NULL,
    fecha_actualizacion      DATETIME(6)   NULL,
    usuario_creacion_id      BIGINT        NULL,
    usuario_actualizacion_id BIGINT        NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_receta_producto (receta_id, producto_id),
    CONSTRAINT fk_receta_det_receta   FOREIGN KEY (receta_id)        REFERENCES recetas (id) ON DELETE CASCADE,
    CONSTRAINT fk_receta_det_producto FOREIGN KEY (producto_id)      REFERENCES productos (id),
    CONSTRAINT fk_receta_det_unidad   FOREIGN KEY (unidad_medida_id) REFERENCES unidades_medida (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE reservas (
    id                       BIGINT       NOT NULL AUTO_INCREMENT,
    sede_id                  BIGINT       NOT NULL,
    cliente_id               BIGINT       NULL,
    mesa_id                  BIGINT       NULL,
    nombre_contacto          VARCHAR(150) NOT NULL,
    telefono                 VARCHAR(30)  NULL,
    fecha_hora               DATETIME(6)  NOT NULL,
    personas                 INT          NOT NULL,
    estado                   ENUM('PENDIENTE','CONFIRMADA','SENTADA','CANCELADA','NO_ASISTIO') NOT NULL DEFAULT 'PENDIENTE',
    observacion              VARCHAR(250) NULL,
    fecha_creacion           DATETIME(6)  NULL,
    fecha_actualizacion      DATETIME(6)  NULL,
    usuario_creacion_id      BIGINT       NULL,
    usuario_actualizacion_id BIGINT       NULL,
    PRIMARY KEY (id),
    KEY idx_reservas_sede_fecha (sede_id, fecha_hora),
    CONSTRAINT fk_reservas_sede    FOREIGN KEY (sede_id)    REFERENCES sedes (id),
    CONSTRAINT fk_reservas_cliente FOREIGN KEY (cliente_id) REFERENCES clientes (id),
    CONSTRAINT fk_reservas_mesa    FOREIGN KEY (mesa_id)    REFERENCES mesas_restaurante (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE turnos_trabajo (
    id                       BIGINT       NOT NULL AUTO_INCREMENT,
    sede_id                  BIGINT       NOT NULL,
    usuario_id               BIGINT       NOT NULL,
    tipo                     ENUM('MANANA','TARDE','NOCHE','PERSONALIZADO') NOT NULL,
    inicio_programado        DATETIME(6)  NOT NULL,
    fin_programado           DATETIME(6)  NOT NULL,
    entrada_real             DATETIME(6)  NULL,
    salida_real              DATETIME(6)  NULL,
    estado                   ENUM('PROGRAMADO','EN_CURSO','FINALIZADO','AUSENTE') NOT NULL DEFAULT 'PROGRAMADO',
    observacion              VARCHAR(250) NULL,
    fecha_creacion           DATETIME(6)  NULL,
    fecha_actualizacion      DATETIME(6)  NULL,
    usuario_creacion_id      BIGINT       NULL,
    usuario_actualizacion_id BIGINT       NULL,
    PRIMARY KEY (id),
    KEY idx_turnos_usuario_inicio (usuario_id, inicio_programado),
    KEY idx_turnos_sede_inicio    (sede_id, inicio_programado),
    CONSTRAINT fk_turnos_sede    FOREIGN KEY (sede_id)    REFERENCES sedes (id),
    CONSTRAINT fk_turnos_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
