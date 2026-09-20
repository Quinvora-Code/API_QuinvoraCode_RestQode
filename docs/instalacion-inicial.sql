/* =============================================================================
   Loloyta: instalacion inicial (SQL Server / Azure SQL Database)
   Deja el sistema listo para empezar a usarlo, SIN datos del restaurante:
     - Los 26 permisos del sistema
     - El rol ADMINISTRADOR con todos los permisos
     - El usuario administrador (usuario: admin)

   ANTES DE EJECUTAR
   1. Inicia la aplicacion apuntando a esta base. Flyway crea las tablas, los
      procedimientos y los catalogos base (empresa, sede, parametros, unidades,
      cliente generico y series de comprobantes).
   2. Reemplaza <<PEGAR_HASH_BCRYPT>> por el hash BCrypt de la clave que elijas.
      Debe empezar con $2a$ o $2b$ (por ejemplo: $2a$10$....). Sin un hash valido
      el usuario existe pero no puede iniciar sesion.

   COMO EJECUTARLO
   - Conectado a la base (no a master), ejecuta el archivo completo.
     DBeaver: Execute SQL Script (Alt+X). Son DOS sentencias: la carga y la verificacion.
   - Se puede ejecutar varias veces: no duplica permisos, rol ni usuario.

   DESPUES
   - Entra con el usuario admin y crea desde el sistema: almacenes, locales,
     categorias, productos, proveedores, mesas, carta y los demas usuarios.
============================================================================= */

-- 1. Instalacion (una sola sentencia)
EXEC sp_executesql N'SET NOCOUNT ON;
SET XACT_ABORT ON;
-- 0. El esquema lo crea Flyway al iniciar la aplicacion
IF OBJECT_ID(N''dbo.usuarios'', N''U'') IS NULL OR OBJECT_ID(N''dbo.permisos'', N''U'') IS NULL
    THROW 50001, N''Falta el esquema. Inicia primero la aplicacion apuntando a esta base para que Flyway cree las tablas, y vuelve a ejecutar este script.'', 1;
BEGIN TRY
    BEGIN TRANSACTION;
    -- 1. Permisos del sistema (Flyway ya los siembra; aqui se completan los que falten)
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
        (N''VER'', N''CONFIGURACION_VER'',   N''Configurar empresa, sedes, series y parametros'',       N''Sistema''),
        (N''VER'', N''AUDITORIA_VER'',       N''Consultar la auditoria de cambios'',                    N''Sistema''),
        (N''VER'', N''SESIONES_VER'',        N''Ver y cerrar sesiones activas'',                        N''Sistema'')
    ) AS v(accion, codigo, descripcion, modulo)
    WHERE NOT EXISTS (SELECT 1 FROM dbo.permisos p WHERE p.codigo = v.codigo);
    -- 2. Rol ADMINISTRADOR (acceso total)
    IF NOT EXISTS (SELECT 1 FROM dbo.roles WHERE nombre = N''ADMINISTRADOR'')
        INSERT INTO dbo.roles ([activo], [descripcion], [es_sistema], [fecha_creacion], [nombre])
        VALUES (1, N''Acceso total al sistema'', 1, SYSDATETIME(), N''ADMINISTRADOR'');
    DECLARE @rolAdmin BIGINT = (SELECT TOP 1 id FROM dbo.roles WHERE nombre = N''ADMINISTRADOR'');
    -- 3. Todos los permisos al rol administrador
    INSERT INTO dbo.rol_permiso ([rol_id], [permiso_id])
    SELECT @rolAdmin, p.id
    FROM dbo.permisos p
    WHERE p.activo = 1
      AND NOT EXISTS (SELECT 1 FROM dbo.rol_permiso rp WHERE rp.rol_id = @rolAdmin AND rp.permiso_id = p.id);
    -- 4. Usuario administrador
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
    (SELECT COUNT(*) FROM dbo.permisos)                                              AS permisos,
    (SELECT COUNT(*) FROM dbo.roles WHERE nombre = N'ADMINISTRADOR')                 AS rol_administrador,
    (SELECT COUNT(*) FROM dbo.rol_permiso rp JOIN dbo.roles r ON r.id = rp.rol_id
      WHERE r.nombre = N'ADMINISTRADOR')                                             AS permisos_del_rol,
    (SELECT COUNT(*) FROM dbo.usuarios WHERE username = N'admin')                    AS usuario_admin,
    (SELECT CASE WHEN password LIKE N'$2%' THEN N'listo' ELSE N'FALTA PEGAR EL HASH' END
       FROM dbo.usuarios WHERE username = N'admin')                                  AS clave,
    (SELECT COUNT(*) FROM dbo.configuracion)                                         AS parametros,
    (SELECT COUNT(*) FROM dbo.unidades_medida)                                       AS unidades,
    (SELECT COUNT(*) FROM dbo.series_comprobante)                                    AS series;
