-- =====================================================================
--  V1 - Esquema base del Sistema Loloyta
-- ---------------------------------------------------------------------
--  Estructura de las 27 tablas tal como existian antes de adoptar Flyway.
--
--  En una base EXISTENTE esta migracion no se ejecuta: Flyway la marca
--  como baseline (spring.flyway.baseline-on-migrate) y aplica desde V2.
--  En una base NUEVA y vacia crea toda la estructura desde cero.
-- =====================================================================

SET FOREIGN_KEY_CHECKS = 0;

CREATE TABLE IF NOT EXISTS `almacenes` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `activo` bit(1) DEFAULT NULL,
  `fecha_creacion` datetime(6) DEFAULT NULL,
  `nombre` varchar(255) DEFAULT NULL,
  `ubicacion` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
CREATE TABLE IF NOT EXISTS `areas` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `nombre` varchar(255) DEFAULT NULL,
  `local_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FKi34g1nmbglpq6769gc1na4sql` (`local_id`),
  CONSTRAINT `FKi34g1nmbglpq6769gc1na4sql` FOREIGN KEY (`local_id`) REFERENCES `locales` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
CREATE TABLE IF NOT EXISTS `carta` (
  `carta_id` bigint NOT NULL AUTO_INCREMENT,
  `disponible` bit(1) NOT NULL,
  `nombre` varchar(255) DEFAULT NULL,
  `precio` double NOT NULL,
  `tipo` enum('BEBIDA','PLATILLO','POSTRE') DEFAULT NULL,
  PRIMARY KEY (`carta_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
CREATE TABLE IF NOT EXISTS `categorias` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `activo` bit(1) DEFAULT NULL,
  `descripcion` varchar(255) DEFAULT NULL,
  `nombre` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
CREATE TABLE IF NOT EXISTS `cocina` (
  `cocina_id` int NOT NULL AUTO_INCREMENT,
  `activo` bit(1) NOT NULL,
  `detalle` varchar(255) DEFAULT NULL,
  `nombre` varchar(255) DEFAULT NULL,
  `numero_mesa` int DEFAULT NULL,
  `precio` decimal(38,2) NOT NULL,
  `estado` enum('LISTO','PREPARANDO','RECIBIDO') DEFAULT NULL,
  `fecha_envio` datetime(6) DEFAULT NULL,
  `fecha_listo` datetime(6) DEFAULT NULL,
  PRIMARY KEY (`cocina_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
CREATE TABLE IF NOT EXISTS `consumo_lote` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `cantidad` double DEFAULT NULL,
  `costo_unitario` double DEFAULT NULL,
  `fecha` datetime(6) DEFAULT NULL,
  `referencia_id` bigint DEFAULT NULL,
  `tipo_movimiento` varchar(255) DEFAULT NULL,
  `almacen_id` bigint DEFAULT NULL,
  `lote_id` bigint DEFAULT NULL,
  `producto_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FK387w1825obo3wbnv7d1p75l1o` (`almacen_id`),
  KEY `FKhdnn6d6d7oclebkf4jusbiw54` (`lote_id`),
  KEY `FKfwk3jh67poxtk5xre3jhisbrc` (`producto_id`),
  CONSTRAINT `FK387w1825obo3wbnv7d1p75l1o` FOREIGN KEY (`almacen_id`) REFERENCES `almacenes` (`id`),
  CONSTRAINT `FKfwk3jh67poxtk5xre3jhisbrc` FOREIGN KEY (`producto_id`) REFERENCES `productos` (`id`),
  CONSTRAINT `FKhdnn6d6d7oclebkf4jusbiw54` FOREIGN KEY (`lote_id`) REFERENCES `stock_lote` (`lote_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
CREATE TABLE IF NOT EXISTS `detalle_merma` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `cantidad` decimal(38,2) DEFAULT NULL,
  `merma_id` bigint DEFAULT NULL,
  `producto_id` bigint DEFAULT NULL,
  `motivo_merma_id` bigint DEFAULT NULL,
  `precio_unitario` double DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FKkkyp60cdpqbc336uc2bqowmn6` (`merma_id`),
  KEY `FKl2iitkgeb8psbgxdy2ln5scni` (`producto_id`),
  KEY `FKnq55xfuhik3p4w7d3i2j93l11` (`motivo_merma_id`),
  CONSTRAINT `FKkkyp60cdpqbc336uc2bqowmn6` FOREIGN KEY (`merma_id`) REFERENCES `mermas` (`id`),
  CONSTRAINT `FKl2iitkgeb8psbgxdy2ln5scni` FOREIGN KEY (`producto_id`) REFERENCES `productos` (`id`),
  CONSTRAINT `FKnq55xfuhik3p4w7d3i2j93l11` FOREIGN KEY (`motivo_merma_id`) REFERENCES `motivos_merma` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
CREATE TABLE IF NOT EXISTS `detalle_movimiento` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `cantidad` decimal(12,2) NOT NULL,
  `stock_antes_destino` decimal(12,2) DEFAULT NULL,
  `stock_antes_origen` decimal(12,2) DEFAULT NULL,
  `stock_despues_destino` decimal(12,2) DEFAULT NULL,
  `stock_despues_origen` decimal(12,2) DEFAULT NULL,
  `movimiento_id` bigint NOT NULL,
  `producto_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FKnf3xt9br738q2o7thd6fjuhc0` (`movimiento_id`),
  KEY `FK2s5fpe2sowghv3janv7a1ahr4` (`producto_id`),
  CONSTRAINT `FK2s5fpe2sowghv3janv7a1ahr4` FOREIGN KEY (`producto_id`) REFERENCES `productos` (`id`),
  CONSTRAINT `FKnf3xt9br738q2o7thd6fjuhc0` FOREIGN KEY (`movimiento_id`) REFERENCES `movimientos` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
CREATE TABLE IF NOT EXISTS `detalle_orden_compra` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `cantidad` decimal(38,2) DEFAULT NULL,
  `importe_total` decimal(38,2) DEFAULT NULL,
  `metodo_pago` varchar(255) DEFAULT NULL,
  `precio_unitario` decimal(38,2) DEFAULT NULL,
  `orden_compra_id` bigint DEFAULT NULL,
  `producto_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FKhyqogg2gbjqnv946oqkop2dsb` (`orden_compra_id`),
  KEY `FK74dm3cxeca26yr4uew367wh5s` (`producto_id`),
  CONSTRAINT `FK74dm3cxeca26yr4uew367wh5s` FOREIGN KEY (`producto_id`) REFERENCES `productos` (`id`),
  CONSTRAINT `FKhyqogg2gbjqnv946oqkop2dsb` FOREIGN KEY (`orden_compra_id`) REFERENCES `ordenes_compra` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
CREATE TABLE IF NOT EXISTS `detalle_salida` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `cantidad_despacho` decimal(38,2) DEFAULT NULL,
  `cantidad_pedido` decimal(38,2) DEFAULT NULL,
  `producto_id` bigint DEFAULT NULL,
  `salida_id` bigint DEFAULT NULL,
  `lote_id` bigint DEFAULT NULL,
  `precio_unitario` double DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FKn5bd3w3vman29clqlrs7kf1e9` (`producto_id`),
  KEY `FKlobr2toqx0as6islbw8px3cg7` (`salida_id`),
  KEY `FKjn3nmely7infnkc5pvpeuqqui` (`lote_id`),
  CONSTRAINT `FKjn3nmely7infnkc5pvpeuqqui` FOREIGN KEY (`lote_id`) REFERENCES `stock_lote` (`lote_id`),
  CONSTRAINT `FKlobr2toqx0as6islbw8px3cg7` FOREIGN KEY (`salida_id`) REFERENCES `salidas` (`id`),
  CONSTRAINT `FKn5bd3w3vman29clqlrs7kf1e9` FOREIGN KEY (`producto_id`) REFERENCES `productos` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
CREATE TABLE IF NOT EXISTS `locales` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `activo` bit(1) DEFAULT NULL,
  `fecha_creacion` datetime(6) DEFAULT NULL,
  `nombre` varchar(255) DEFAULT NULL,
  `ubicacion` varchar(255) DEFAULT NULL,
  `almacen_id` bigint DEFAULT NULL,
  `tiene_areas` bit(1) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FKe14n11k9kafkrjcexdh6gr08t` (`almacen_id`),
  CONSTRAINT `FKe14n11k9kafkrjcexdh6gr08t` FOREIGN KEY (`almacen_id`) REFERENCES `almacenes` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
CREATE TABLE IF NOT EXISTS `mermas` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `estado` varchar(255) DEFAULT NULL,
  `fecha` datetime(6) DEFAULT NULL,
  `observacion` varchar(255) DEFAULT NULL,
  `almacen_id` bigint DEFAULT NULL,
  `motivo_merma_id` bigint DEFAULT NULL,
  `usuario_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FK7mr062bj4hxlek7swwjwrd2dw` (`almacen_id`),
  KEY `FKmyjymnj40r1wnd9883a1ip00e` (`motivo_merma_id`),
  KEY `FKns8xuyalff7s4yb9pmr59f9sy` (`usuario_id`),
  CONSTRAINT `FK7mr062bj4hxlek7swwjwrd2dw` FOREIGN KEY (`almacen_id`) REFERENCES `almacenes` (`id`),
  CONSTRAINT `FKmyjymnj40r1wnd9883a1ip00e` FOREIGN KEY (`motivo_merma_id`) REFERENCES `motivos_merma` (`id`),
  CONSTRAINT `FKns8xuyalff7s4yb9pmr59f9sy` FOREIGN KEY (`usuario_id`) REFERENCES `usuarios` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
CREATE TABLE IF NOT EXISTS `mesas_restaurante` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `activo` bit(1) NOT NULL,
  `nombre` varchar(100) NOT NULL,
  `numero` int NOT NULL,
  `posicion_x` int DEFAULT NULL,
  `posicion_y` int DEFAULT NULL,
  `alto` int DEFAULT NULL,
  `ancho` int DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKhptoni3ak9c3m3ttg7cksw9ig` (`numero`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
CREATE TABLE IF NOT EXISTS `motivos_merma` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `descripcion` varchar(255) DEFAULT NULL,
  `nombre` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
CREATE TABLE IF NOT EXISTS `movimientos` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `cantidad` decimal(38,2) DEFAULT NULL,
  `fecha` datetime(6) DEFAULT NULL,
  `tipo` varchar(255) DEFAULT NULL,
  `almacen_id` bigint DEFAULT NULL,
  `almacen_destino_id` bigint DEFAULT NULL,
  `merma_id` bigint DEFAULT NULL,
  `orden_compra_id` bigint DEFAULT NULL,
  `producto_id` bigint DEFAULT NULL,
  `salida_id` bigint DEFAULT NULL,
  `usuario_id` bigint DEFAULT NULL,
  `areas_destino` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FKm2miu08yy320twoqiu99kwpor` (`almacen_id`),
  KEY `FKk6jx9y0sn25tnqkqfngisw8tq` (`almacen_destino_id`),
  KEY `FKpw88wsme414ut7m562rkbx0la` (`merma_id`),
  KEY `FKmtxa49ut6sgelx5wj72yuonuu` (`orden_compra_id`),
  KEY `FK114r6r1i2sn7g9i8qtou9ui8s` (`producto_id`),
  KEY `FKch9pj3tdwfcqv3ylqpqgk5p7c` (`salida_id`),
  KEY `FK2ofduyqqwmyyf07vue5g6iv7m` (`usuario_id`),
  CONSTRAINT `FK114r6r1i2sn7g9i8qtou9ui8s` FOREIGN KEY (`producto_id`) REFERENCES `productos` (`id`),
  CONSTRAINT `FK2ofduyqqwmyyf07vue5g6iv7m` FOREIGN KEY (`usuario_id`) REFERENCES `usuarios` (`id`),
  CONSTRAINT `FKch9pj3tdwfcqv3ylqpqgk5p7c` FOREIGN KEY (`salida_id`) REFERENCES `salidas` (`id`),
  CONSTRAINT `FKk6jx9y0sn25tnqkqfngisw8tq` FOREIGN KEY (`almacen_destino_id`) REFERENCES `almacenes` (`id`),
  CONSTRAINT `FKm2miu08yy320twoqiu99kwpor` FOREIGN KEY (`almacen_id`) REFERENCES `almacenes` (`id`),
  CONSTRAINT `FKmtxa49ut6sgelx5wj72yuonuu` FOREIGN KEY (`orden_compra_id`) REFERENCES `ordenes_compra` (`id`),
  CONSTRAINT `FKpw88wsme414ut7m562rkbx0la` FOREIGN KEY (`merma_id`) REFERENCES `mermas` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
CREATE TABLE IF NOT EXISTS `ordenes_compra` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `estado` varchar(255) DEFAULT NULL,
  `fecha` datetime(6) DEFAULT NULL,
  `metodo_pago` varchar(255) DEFAULT NULL,
  `monto_total` double DEFAULT NULL,
  `almacen_id` bigint DEFAULT NULL,
  `creado_por` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FKcvlwm5flgimm0v419b0sf67hl` (`almacen_id`),
  KEY `FK9iptd23jc1q24vtern9lkaesy` (`creado_por`),
  CONSTRAINT `FK9iptd23jc1q24vtern9lkaesy` FOREIGN KEY (`creado_por`) REFERENCES `usuarios` (`id`),
  CONSTRAINT `FKcvlwm5flgimm0v419b0sf67hl` FOREIGN KEY (`almacen_id`) REFERENCES `almacenes` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
CREATE TABLE IF NOT EXISTS `permisos` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `accion` varchar(50) NOT NULL,
  `activo` bit(1) NOT NULL,
  `codigo` varchar(80) NOT NULL,
  `descripcion` varchar(150) DEFAULT NULL,
  `modulo` varchar(50) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKqd54p03hosdl6igbhtn1o1r3l` (`codigo`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
CREATE TABLE IF NOT EXISTS `productos` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `activo` bit(1) NOT NULL,
  `descripcion` varchar(180) DEFAULT NULL,
  `fecha_creacion` datetime(6) DEFAULT NULL,
  `nombre` varchar(80) NOT NULL,
  `precio_actual` double NOT NULL,
  `stock_minimo` double NOT NULL,
  `unidad_medida` varchar(20) NOT NULL,
  `categoria_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FK2fwq10nwymfv7fumctxt9vpgb` (`categoria_id`),
  CONSTRAINT `FK2fwq10nwymfv7fumctxt9vpgb` FOREIGN KEY (`categoria_id`) REFERENCES `categorias` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
CREATE TABLE IF NOT EXISTS `proveedores` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `activo` bit(1) DEFAULT NULL,
  `correo` varchar(255) DEFAULT NULL,
  `direccion` varchar(255) DEFAULT NULL,
  `fecha_creacion` datetime(6) DEFAULT NULL,
  `nombre` varchar(255) DEFAULT NULL,
  `ruc` varchar(255) DEFAULT NULL,
  `telefono` varchar(255) DEFAULT NULL,
  `condicion_sunat` varchar(255) DEFAULT NULL,
  `estado_sunat` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
CREATE TABLE IF NOT EXISTS `rol_permiso` (
  `rol_id` bigint NOT NULL,
  `permiso_id` bigint NOT NULL,
  KEY `FK1cuj3yod3ci90fds9hv6dfed7` (`permiso_id`),
  KEY `FKsfps2dfuosroh7vg5bihe13y1` (`rol_id`),
  CONSTRAINT `FK1cuj3yod3ci90fds9hv6dfed7` FOREIGN KEY (`permiso_id`) REFERENCES `permisos` (`id`),
  CONSTRAINT `FKsfps2dfuosroh7vg5bihe13y1` FOREIGN KEY (`rol_id`) REFERENCES `roles` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
CREATE TABLE IF NOT EXISTS `roles` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `activo` bit(1) NOT NULL,
  `descripcion` varchar(150) DEFAULT NULL,
  `es_sistema` bit(1) NOT NULL,
  `fecha_creacion` datetime(6) NOT NULL,
  `nombre` varchar(50) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKldv0v52e0udsh2h1rs0r0gw1n` (`nombre`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
CREATE TABLE IF NOT EXISTS `salidas` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `estado` varchar(255) DEFAULT NULL,
  `fecha` datetime(6) DEFAULT NULL,
  `tipo_destino` varchar(255) DEFAULT NULL,
  `almacen_destino_id` bigint DEFAULT NULL,
  `almacen_id` bigint DEFAULT NULL,
  `local_id` bigint DEFAULT NULL,
  `usuario_id` bigint DEFAULT NULL,
  `areas_destino` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FKivv82357g9yopx9p7o7r7sbw` (`almacen_destino_id`),
  KEY `FK5cks8axufty2wc92189g6yxv` (`almacen_id`),
  KEY `FKsmdh1cwywcuqmf6ajne1h156e` (`local_id`),
  KEY `FKdmonpwpoofqmdrwpfhtxihgdd` (`usuario_id`),
  CONSTRAINT `FK5cks8axufty2wc92189g6yxv` FOREIGN KEY (`almacen_id`) REFERENCES `almacenes` (`id`),
  CONSTRAINT `FKdmonpwpoofqmdrwpfhtxihgdd` FOREIGN KEY (`usuario_id`) REFERENCES `usuarios` (`id`),
  CONSTRAINT `FKivv82357g9yopx9p7o7r7sbw` FOREIGN KEY (`almacen_destino_id`) REFERENCES `almacenes` (`id`),
  CONSTRAINT `FKsmdh1cwywcuqmf6ajne1h156e` FOREIGN KEY (`local_id`) REFERENCES `locales` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
CREATE TABLE IF NOT EXISTS `stock` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `cantidad` decimal(38,2) DEFAULT NULL,
  `ultima_actualizacion` datetime(6) DEFAULT NULL,
  `almacen_id` bigint NOT NULL,
  `producto_id` bigint NOT NULL,
  `proveedor_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKdwt5fuiii4qxq2tmt93icwhci` (`almacen_id`,`producto_id`),
  KEY `FKp1b1f0ghvhgcwe4xyvjghectj` (`producto_id`),
  KEY `FKniulcqv2swrxamph72kfnb1mv` (`proveedor_id`),
  CONSTRAINT `FK3nvhey6kf4r07rcmg8cdshr1u` FOREIGN KEY (`almacen_id`) REFERENCES `almacenes` (`id`),
  CONSTRAINT `FKniulcqv2swrxamph72kfnb1mv` FOREIGN KEY (`proveedor_id`) REFERENCES `proveedores` (`id`),
  CONSTRAINT `FKp1b1f0ghvhgcwe4xyvjghectj` FOREIGN KEY (`producto_id`) REFERENCES `productos` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
CREATE TABLE IF NOT EXISTS `stock_lote` (
  `lote_id` bigint NOT NULL AUTO_INCREMENT,
  `activo` bit(1) DEFAULT NULL,
  `cantidad_disponible` double DEFAULT NULL,
  `cantidad_inicial` double DEFAULT NULL,
  `costo_unitario` double DEFAULT NULL,
  `fecha_ingreso` datetime(6) DEFAULT NULL,
  `fecha_vencimiento` datetime(6) DEFAULT NULL,
  `almacen_id` bigint DEFAULT NULL,
  `producto_id` bigint DEFAULT NULL,
  `codigo_lote` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`lote_id`),
  KEY `FKt2qr9ntss8dw8p9afxrx2qu9q` (`almacen_id`),
  KEY `FK9d8sk0o91trw0wo60uh1gpowf` (`producto_id`),
  CONSTRAINT `FK9d8sk0o91trw0wo60uh1gpowf` FOREIGN KEY (`producto_id`) REFERENCES `productos` (`id`),
  CONSTRAINT `FKt2qr9ntss8dw8p9afxrx2qu9q` FOREIGN KEY (`almacen_id`) REFERENCES `almacenes` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
CREATE TABLE IF NOT EXISTS `usuario_almacen` (
  `usuario_id` bigint NOT NULL,
  `almacen_id` bigint NOT NULL,
  KEY `FKgoecb5d6kdauvtiiw1fjev5lk` (`almacen_id`),
  KEY `FKi9sqexhbqftvvko3fafgekv6h` (`usuario_id`),
  CONSTRAINT `FKgoecb5d6kdauvtiiw1fjev5lk` FOREIGN KEY (`almacen_id`) REFERENCES `almacenes` (`id`),
  CONSTRAINT `FKi9sqexhbqftvvko3fafgekv6h` FOREIGN KEY (`usuario_id`) REFERENCES `usuarios` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
CREATE TABLE IF NOT EXISTS `usuarios` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `activo` bit(1) NOT NULL,
  `apellido` varchar(80) NOT NULL,
  `correo` varchar(120) DEFAULT NULL,
  `dni` varchar(20) DEFAULT NULL,
  `fecha_creacion` datetime(6) NOT NULL,
  `nombre` varchar(80) NOT NULL,
  `password` varchar(255) NOT NULL,
  `puede_salida_entre_almacenes` bit(1) NOT NULL,
  `telefono` varchar(20) DEFAULT NULL,
  `ultimo_acceso` datetime(6) DEFAULT NULL,
  `username` varchar(50) NOT NULL,
  `rol_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKm2dvbwfge291euvmk6vkkocao` (`username`),
  UNIQUE KEY `UKcdmw5hxlfj78uf4997i3qyyw5` (`correo`),
  UNIQUE KEY `UKggd9d47p8x7m0ajavk1ayuyqs` (`dni`),
  KEY `FKqf5elo4jcq7qrt83oi0qmenjo` (`rol_id`),
  CONSTRAINT `FKqf5elo4jcq7qrt83oi0qmenjo` FOREIGN KEY (`rol_id`) REFERENCES `roles` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
CREATE TABLE IF NOT EXISTS `venta` (
  `venta_id` bigint NOT NULL AUTO_INCREMENT,
  `detalle` varchar(255) DEFAULT NULL,
  `fecha` datetime(6) DEFAULT NULL,
  `nombre` varchar(255) DEFAULT NULL,
  `numero_mesa` int DEFAULT NULL,
  `precio` decimal(38,2) DEFAULT NULL,
  `cocina_id` int DEFAULT NULL,
  PRIMARY KEY (`venta_id`),
  KEY `FKfjq1swv1qq3ad6dnji9yp5cri` (`cocina_id`),
  CONSTRAINT `FKfjq1swv1qq3ad6dnji9yp5cri` FOREIGN KEY (`cocina_id`) REFERENCES `cocina` (`cocina_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

SET FOREIGN_KEY_CHECKS = 1;
