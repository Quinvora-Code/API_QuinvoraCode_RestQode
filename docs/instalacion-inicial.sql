/* =============================================================================
   Loloyta: datos iniciales (SQL Server / Azure SQL Database)
   Deja el sistema listo para usarse, SIN datos del restaurante:
     - Empresa y sede principal
     - 19 parametros del sistema (IGV, cocina, inventario, caja, compras, alertas)
     - 9 unidades de medida y sus conversiones (KG a G, LTS a ML)
     - Cliente generico y series de comprobantes (T001, B001, F001)
     - Los 28 permisos y el rol ADMINISTRADOR con todos ellos
     - El usuario administrador (usuario: admin)

   ANTES DE EJECUTAR
   1. La estructura debe existir: ejecuta docs/esquema-completo.sql, o inicia la
      aplicacion apuntando a una base vacia para que Flyway la cree.
   2. Reemplaza <<PEGAR_HASH_BCRYPT>> por el hash BCrypt de la clave que elijas.
      Empieza con $2a$, $2b$ o $2y$. Sin un hash valido el usuario no puede entrar.
      En Mac o Linux:  htpasswd -bnBC 10 "" 'TuClave' | tr -d ':\n'

   COMO EJECUTARLO
   - Conectado a la base (no a master), ejecuta el archivo completo.
     DBeaver: Execute SQL Script (Alt+X). Son DOS sentencias: la carga y la verificacion.
   - Se puede ejecutar varias veces: no duplica nada.

   DESPUES
   - Entra con el usuario admin y crea desde el sistema: almacenes, locales,
     categorias, productos, proveedores, mesas, carta y los demas usuarios.
============================================================================= */

-- 1. Datos iniciales (una sola sentencia)
EXEC sp_executesql N'SET NOCOUNT ON;
SET XACT_ABORT ON;
-- 0. La estructura debe existir (docs/esquema-completo.sql o el arranque de la aplicacion)
IF OBJECT_ID(N''dbo.usuarios'', N''U'') IS NULL OR OBJECT_ID(N''dbo.configuracion'', N''U'') IS NULL
    THROW 50001, N''Falta la estructura. Ejecuta primero docs/esquema-completo.sql (o inicia la aplicacion para que Flyway la cree) y vuelve a ejecutar este script.'', 1;
BEGIN TRY
    BEGIN TRANSACTION;
    -- 1. Empresa y sede principal
    IF NOT EXISTS (SELECT 1 FROM dbo.empresa)
    BEGIN
        SET IDENTITY_INSERT dbo.empresa ON;
        INSERT INTO dbo.empresa ([id], [razon_social], [nombre_comercial], [moneda], [fecha_creacion])
        VALUES (1, N''Loloyta'', N''Loloyta'', N''PEN'', SYSDATETIME());
        SET IDENTITY_INSERT dbo.empresa OFF;
    END;
    IF NOT EXISTS (SELECT 1 FROM dbo.sedes)
    BEGIN
        SET IDENTITY_INSERT dbo.sedes ON;
        INSERT INTO dbo.sedes ([id], [empresa_id], [nombre], [activo], [fecha_creacion])
        VALUES (1, 1, N''Sede Principal'', 1, SYSDATETIME());
        SET IDENTITY_INSERT dbo.sedes OFF;
    END;
    -- 2. Parametros del sistema
    INSERT INTO dbo.configuracion ([clave], [valor], [tipo], [grupo], [descripcion], [fecha_creacion])
    SELECT v.clave, v.valor, v.tipo, v.grupo, v.descripcion, SYSDATETIME()
    FROM (VALUES
        (N''general.igv_porcentaje'',             N''18'',     N''NUMERO'',   N''GENERAL'',      N''Porcentaje de IGV aplicado a los comprobantes''),
        (N''general.sede_principal_id'',          N''1'',      N''NUMERO'',   N''GENERAL'',      N''Sede asignada por defecto a los registros nuevos''),
        (N''kds.minutos_alerta'',                 N''15'',     N''NUMERO'',   N''COCINA'',       N''Minutos de espera para pintar un pedido en amarillo''),
        (N''kds.minutos_critico'',                N''30'',     N''NUMERO'',   N''COCINA'',       N''Minutos de espera para pintar un pedido en rojo''),
        (N''inventario.descontar_por_receta'',    N''false'',  N''BOOLEANO'', N''INVENTARIO'',   N''Al cobrar un pedido, descontar del almacen los insumos de cada receta''),
        (N''inventario.almacen_restaurante_id'',  N'''',       N''NUMERO'',   N''INVENTARIO'',   N''Almacen del que se descuentan los insumos de las recetas''),
        (N''inventario.dias_alerta_vencimiento'', N''7'',      N''NUMERO'',   N''INVENTARIO'',   N''Dias de anticipacion para avisar lotes por vencer''),
        (N''caja.requerir_turno_abierto'',        N''false'',  N''BOOLEANO'', N''CAJA'',         N''Exigir un turno de caja abierto para poder cobrar''),
        (N''seguridad.max_intentos_login'',       N''5'',      N''NUMERO'',   N''SEGURIDAD'',    N''Intentos fallidos antes de bloquear la cuenta''),
        (N''seguridad.minutos_bloqueo'',          N''15'',     N''NUMERO'',   N''SEGURIDAD'',    N''Minutos que la cuenta permanece bloqueada''),
        (N''comprobantes.tipo_por_defecto'',      N''TICKET'', N''TEXTO'',    N''COMPROBANTES'', N''Comprobante sugerido al cobrar: TICKET, BOLETA o FACTURA''),
        (N''compras.dias_cobertura'',             N''7'',      N''NUMERO'',   N''COMPRAS'',      N''Dias de consumo que debe cubrir una compra sugerida''),
        (N''compras.dias_historial'',             N''56'',     N''NUMERO'',   N''COMPRAS'',      N''Dias de historial que se miran para calcular el consumo diario''),
        (N''compras.dias_entrega_defecto'',       N''2'',      N''NUMERO'',   N''COMPRAS'',      N''Dias que demora un proveedor cuando no esta registrado''),
        (N''compras.factor_seguridad'',           N''1.65'',   N''NUMERO'',   N''COMPRAS'',      N''Colchon ante consumo irregular (1.65 cubre el 95% de los casos)''),
        (N''alertas.ordenes_pendientes'',         N''5'',      N''NUMERO'',   N''ALERTAS'',      N''Ordenes de compra pendientes a partir de las cuales se avisa''),
        (N''alertas.gasto_diario_factor'',        N''2'',      N''NUMERO'',   N''ALERTAS'',      N''Cuantas veces el gasto promedio diario se considera inusual''),
        (N''alertas.salidas_dia_factor'',         N''2'',      N''NUMERO'',   N''ALERTAS'',      N''Cuantas veces el promedio de salidas diarias se considera inusual''),
        (N''anulacion.horas_limite'',             N''48'',     N''NUMERO'',   N''ALMACEN'',      N''Horas que un documento confirmado sigue siendo anulable'')
    ) AS v(clave, valor, tipo, grupo, descripcion)
    WHERE NOT EXISTS (SELECT 1 FROM dbo.configuracion c WHERE c.clave = v.clave);
    -- 3. Unidades de medida y conversiones
    INSERT INTO dbo.unidades_medida ([codigo], [nombre], [tipo], [fecha_creacion])
    SELECT v.codigo, v.nombre, v.tipo, SYSDATETIME()
    FROM (VALUES
        (N''KG'', N''Kilogramo'', N''MASA''), (N''G'', N''Gramo'', N''MASA''),
        (N''LTS'', N''Litro'', N''VOLUMEN''), (N''ML'', N''Mililitro'', N''VOLUMEN''),
        (N''UND'', N''Unidad'', N''UNIDAD''), (N''PORC'', N''Porcion'', N''UNIDAD''),
        (N''BOTELLA'', N''Botella'', N''UNIDAD''), (N''CAJA'', N''Caja'', N''UNIDAD''),
        (N''PAQ'', N''Paquete'', N''UNIDAD'')
    ) AS v(codigo, nombre, tipo)
    WHERE NOT EXISTS (SELECT 1 FROM dbo.unidades_medida u WHERE u.codigo = v.codigo);
    INSERT INTO dbo.conversiones_unidad ([unidad_origen_id], [unidad_destino_id], [factor], [fecha_creacion])
    SELECT o.id, d.id, 1000, SYSDATETIME()
    FROM dbo.unidades_medida o
    CROSS JOIN dbo.unidades_medida d
    WHERE ((o.codigo = N''KG'' AND d.codigo = N''G'') OR (o.codigo = N''LTS'' AND d.codigo = N''ML''))
      AND NOT EXISTS (SELECT 1 FROM dbo.conversiones_unidad c
                       WHERE c.unidad_origen_id = o.id AND c.unidad_destino_id = d.id AND c.producto_id IS NULL);
    -- 4. Cliente generico y series de comprobantes
    IF NOT EXISTS (SELECT 1 FROM dbo.clientes)
    BEGIN
        SET IDENTITY_INSERT dbo.clientes ON;
        INSERT INTO dbo.clientes ([id], [tipo_documento], [numero_documento], [nombre], [fecha_creacion])
        VALUES (1, N''SIN_DOCUMENTO'', NULL, N''CLIENTES VARIOS'', SYSDATETIME());
        SET IDENTITY_INSERT dbo.clientes OFF;
    END;
    INSERT INTO dbo.series_comprobante ([sede_id], [tipo], [serie], [fecha_creacion])
    SELECT 1, v.tipo, v.serie, SYSDATETIME()
    FROM (VALUES (N''TICKET'', N''T001''), (N''BOLETA'', N''B001''), (N''FACTURA'', N''F001'')) AS v(tipo, serie)
    WHERE NOT EXISTS (SELECT 1 FROM dbo.series_comprobante s WHERE s.serie = v.serie);
    -- 5. Permisos del sistema
    INSERT INTO dbo.permisos ([accion], [activo], [codigo], [descripcion], [modulo], [fecha_creacion])
    SELECT v.accion, 1, v.codigo, v.descripcion, v.modulo, SYSDATETIME()
    FROM (VALUES
        (N''VER'', N''DASHBOARD_VER'',       N''Ver el panel de inicio'',                               N''Inicio''),
        (N''VER'', N''PRODUCTOS_VER'',       N''Visualizar catálogo de productos'',                     N''Productos''),
        (N''VER'', N''ORDENES_VER'',         N''Visualizar órdenes de ingreso'',                        N''Ordenes''),
        (N''VER'', N''SALIDAS_VER'',         N''Visualizar salidas de almacén'',                        N''Salidas''),
        (N''VER'', N''MERMAS_VER'',          N''Visualizar control de mermas'',                         N''Mermas''),
        (N''VER'', N''PROVEEDORES_VER'',     N''Visualizar lista de proveedores'',                      N''Proveedores''),
        (N''VER'', N''STOCK_VER'',           N''Visualizar niveles de inventario'',                     N''Stock''),
        (N''VER'', N''MOVIMIENTOS_VER'',     N''Visualizar historial de movimientos'',                  N''Movimientos''),
        (N''VER'', N''ALMACENES_VER'',       N''Visualizar almacenes'',                                 N''Almacenes''),
        (N''VER'', N''LOCALES_VER'',         N''Visualizar locales'',                                   N''Locales''),
        (N''VER'', N''UNIDADES_VER'',        N''Gestionar unidades de medida y conversiones'',          N''Inventario''),
        (N''VER'', N''USUARIOS_VER'',        N''Gestionar usuarios del sistema'',                       N''Usuarios''),
        (N''VER'', N''ROLES_VER'',           N''Gestionar roles y accesos'',                            N''Roles''),
        (N''VER'', N''COCINA_VER'',          N''Visualizar y gestionar pedidos en el panel de cocina'', N''Cocina''),
        (N''VER'', N''MESAS_VER'',           N''Atender mesas y tomar pedidos del restaurante'',        N''Mesas''),
        (N''VER'', N''CARTA_VER'',           N''Gestionar la carta, menú y diseño del plano'',          N''Restaurante Admin''),
        (N''VER'', N''VENTAS_VER'',          N''Visualizar el reporte de ventas del restaurante'',      N''Ventas Restaurante''),
        (N''VER'', N''CAJA_VER'',            N''Abrir, operar y cerrar caja; cobrar pedidos'',          N''Caja''),
        (N''VER'', N''CLIENTES_VER'',        N''Gestionar clientes'',                                   N''Clientes''),
        (N''VER'', N''RESERVAS_VER'',        N''Gestionar reservas de mesas'',                          N''Reservas''),
        (N''VER'', N''TURNOS_VER'',          N''Programar turnos y registrar asistencia'',              N''Personal''),
        (N''VER'', N''REPORTES_VER'',        N''Acceder al centro de reportes'',                        N''Reportes''),
        (N''VER'', N''GASTOSPRODUCTOS_VER'', N''Ver el reporte de gastos por producto'',                N''Reportes''),
        (N''VER'', N''GASTOSPROVEEDORES_VER'', N''Ver el reporte de gastos por proveedor'',               N''Reportes''),
        (N''VER'', N''MOVIMIENTOS_ANULAR'',   N''Anular documentos confirmados y devolver el stock'',    N''Almacen''),
        (N''VER'', N''CONFIGURACION_VER'',   N''Configurar empresa, sedes, series y parametros'',       N''Sistema''),
        (N''VER'', N''AUDITORIA_VER'',       N''Consultar la auditoria de cambios'',                    N''Sistema''),
        (N''VER'', N''SESIONES_VER'',        N''Ver y cerrar sesiones activas'',                        N''Sistema'')
    ) AS v(accion, codigo, descripcion, modulo)
    WHERE NOT EXISTS (SELECT 1 FROM dbo.permisos p WHERE p.codigo = v.codigo);
    -- 6. Rol ADMINISTRADOR con acceso total
    IF NOT EXISTS (SELECT 1 FROM dbo.roles WHERE nombre = N''ADMINISTRADOR'')
        INSERT INTO dbo.roles ([activo], [descripcion], [es_sistema], [fecha_creacion], [nombre])
        VALUES (1, N''Acceso total al sistema'', 1, SYSDATETIME(), N''ADMINISTRADOR'');
    DECLARE @rolAdmin BIGINT = (SELECT TOP 1 id FROM dbo.roles WHERE nombre = N''ADMINISTRADOR'');
    INSERT INTO dbo.rol_permiso ([rol_id], [permiso_id])
    SELECT @rolAdmin, p.id
    FROM dbo.permisos p
    WHERE p.activo = 1
      AND NOT EXISTS (SELECT 1 FROM dbo.rol_permiso rp WHERE rp.rol_id = @rolAdmin AND rp.permiso_id = p.id);
    -- 7. Usuario administrador
    --    La clave va cifrada con BCrypt: reemplaza <<PEGAR_HASH_BCRYPT>> por el hash ($2a$10$...).
    IF NOT EXISTS (SELECT 1 FROM dbo.usuarios WHERE username = N''admin'')
        INSERT INTO dbo.usuarios ([activo], [apellido], [correo], [dni], [fecha_creacion], [nombre], [password],
                                  [puede_salida_entre_almacenes], [telefono], [ultimo_acceso], [username],
                                  [rol_id], [intentos_fallidos])
        VALUES (1, N''Sistema'', NULL, NULL, SYSDATETIME(), N''Administrador'', N''<<PEGAR_HASH_BCRYPT>>'',
                1, NULL, NULL, N''admin'', @rolAdmin, 0);
    COMMIT TRANSACTION;
    PRINT N''Instalacion inicial completa.'';
END TRY
BEGIN CATCH
    IF @@TRANCOUNT > 0 ROLLBACK TRANSACTION;
    THROW;
END CATCH;';

-- 2. Verificacion
SELECT
    (SELECT COUNT(*) FROM dbo.empresa)                                               AS empresa,
    (SELECT COUNT(*) FROM dbo.sedes)                                                 AS sedes,
    (SELECT COUNT(*) FROM dbo.configuracion)                                         AS parametros,
    (SELECT COUNT(*) FROM dbo.unidades_medida)                                       AS unidades,
    (SELECT COUNT(*) FROM dbo.conversiones_unidad)                                   AS conversiones,
    (SELECT COUNT(*) FROM dbo.series_comprobante)                                    AS series,
    (SELECT COUNT(*) FROM dbo.permisos)                                              AS permisos,
    (SELECT COUNT(*) FROM dbo.rol_permiso rp JOIN dbo.roles r ON r.id = rp.rol_id
      WHERE r.nombre = N'ADMINISTRADOR')                                             AS permisos_del_rol,
    (SELECT COUNT(*) FROM dbo.usuarios WHERE username = N'admin')                    AS usuario_admin,
    (SELECT CASE WHEN password LIKE N'$2%' THEN N'listo' ELSE N'FALTA PEGAR EL HASH' END
       FROM dbo.usuarios WHERE username = N'admin')                                  AS clave,
    (SELECT COUNT(*) FROM dbo.productos) + (SELECT COUNT(*) FROM dbo.almacenes)
      + (SELECT COUNT(*) FROM dbo.pedidos)                                           AS datos_del_restaurante;
