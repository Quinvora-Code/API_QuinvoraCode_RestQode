-- =====================================================================
--  Permiso del reporte de gastos por proveedor
-- ---------------------------------------------------------------------
--  El permiso nace aqui y no en V1: V1 ya esta aplicada en produccion y
--  tocarla cambia su checksum, con lo que Flyway se niega a arrancar.
--  Todo permiso nuevo va siempre en una migracion nueva.
--
--  Se agrega tambien a los roles que ya pueden ver los otros reportes,
--  para que el administrador no tenga que asignarlo a mano.
-- =====================================================================

INSERT INTO dbo.[permisos] ([accion], [activo], [codigo], [descripcion], [modulo], [fecha_creacion])
SELECT N'VER', 1, N'GASTOSPROVEEDORES_VER', N'Ver el reporte de gastos por proveedor', N'Reportes', SYSDATETIME()
WHERE NOT EXISTS (SELECT 1 FROM dbo.[permisos] WHERE [codigo] = N'GASTOSPROVEEDORES_VER');
GO

INSERT INTO dbo.[rol_permiso] ([rol_id], [permiso_id])
SELECT rp.[rol_id], nuevo.[id]
FROM dbo.[rol_permiso] rp
INNER JOIN dbo.[permisos] p     ON p.[id] = rp.[permiso_id] AND p.[codigo] = N'GASTOSPRODUCTOS_VER'
CROSS JOIN dbo.[permisos] nuevo
WHERE nuevo.[codigo] = N'GASTOSPROVEEDORES_VER'
  AND NOT EXISTS (SELECT 1 FROM dbo.[rol_permiso] x
                  WHERE x.[rol_id] = rp.[rol_id] AND x.[permiso_id] = nuevo.[id]);
GO
