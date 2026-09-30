--Valiacion d base de datos si existe el permiso GASTOSPROVEEDORES_VER

IF NOT EXISTS (
    SELECT 1
    FROM dbo.[permisos]
    WHERE [codigo] = N'GASTOSPROVEEDORES_VER'
)
BEGIN
    INSERT INTO dbo.[permisos] ([accion], [activo], [codigo], [descripcion], [modulo], [fecha_creacion])
    VALUES (
        N'VER',
        1,
        N'GASTOSPROVEEDORES_VER',
        N'Ver el reporte de gastos por proveedor',
        N'Reportes',
        SYSDATETIME()
    );
END;
