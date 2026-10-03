-- =====================================================================
--  Anulacion de documentos confirmados
-- ---------------------------------------------------------------------
--  Un movimiento confirmado no se edita ni se borra: registra lo que
--  paso. Cuando el almacenero se equivoca, un supervisor anula el
--  documento y el sistema devuelve el stock con un movimiento de ajuste.
--  En el historial quedan los dos hechos: el error y la correccion.
--
--  Cada paso comprueba antes si ya existe, para que la migracion corra
--  igual sobre una base nueva o sobre una ya instalada.
-- =====================================================================

-- ---------------------------------------------------------------------
-- Quien anulo, que anulo, cuando y por que
-- ---------------------------------------------------------------------
IF OBJECT_ID('dbo.anulaciones', 'U') IS NULL
CREATE TABLE dbo.[anulaciones] (
    [id] BIGINT IDENTITY(1, 1) NOT NULL,
    [documento_tipo] NVARCHAR(20) NOT NULL,
    [documento_id] BIGINT NOT NULL,
    [motivo] NVARCHAR(300) NOT NULL,
    [fecha] DATETIME2(6) NOT NULL,
    [usuario_id] BIGINT NULL,
    [fecha_creacion] DATETIME2(6) NULL,
    [fecha_actualizacion] DATETIME2(6) NULL,
    [usuario_creacion_id] BIGINT NULL,
    [usuario_actualizacion_id] BIGINT NULL,
    CONSTRAINT [PK_anulaciones] PRIMARY KEY ([id]),
    CONSTRAINT [CK_anulaciones_documento_tipo] CHECK ([documento_tipo] IN (N'ORDEN_COMPRA', N'SALIDA', N'MERMA'))
);
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'uk_anulaciones_documento')
    CREATE UNIQUE INDEX [uk_anulaciones_documento] ON dbo.[anulaciones] ([documento_tipo], [documento_id]);
GO

IF NOT EXISTS (SELECT 1 FROM sys.foreign_keys WHERE name = N'fk_anulaciones_usuario')
    ALTER TABLE dbo.[anulaciones] WITH CHECK ADD CONSTRAINT [fk_anulaciones_usuario]
        FOREIGN KEY ([usuario_id]) REFERENCES dbo.[usuarios] ([id]);
GO

-- ---------------------------------------------------------------------
-- El movimiento no se borra: se marca. Asi el historial sigue contando
-- lo que paso y los reportes dejan de sumar lo que nunca ocurrio.
-- ---------------------------------------------------------------------
IF COL_LENGTH('dbo.movimientos', 'anulado') IS NULL
    ALTER TABLE dbo.[movimientos] ADD [anulado] BIT NOT NULL
        CONSTRAINT [DF_movimientos_anulado] DEFAULT 0;
GO
IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'idx_movimientos_anulado' AND object_id = OBJECT_ID('dbo.movimientos'))
    CREATE INDEX [idx_movimientos_anulado] ON dbo.[movimientos] ([anulado]);
GO

-- ---------------------------------------------------------------------
-- Permiso propio: quien se equivoca no deberia poder borrar su error
-- ---------------------------------------------------------------------
INSERT INTO dbo.[permisos] ([accion], [activo], [codigo], [descripcion], [modulo], [fecha_creacion])
SELECT N'VER', 1, N'MOVIMIENTOS_ANULAR', N'Anular documentos confirmados y devolver el stock', N'Almacen', SYSDATETIME()
WHERE NOT EXISTS (SELECT 1 FROM dbo.[permisos] WHERE [codigo] = N'MOVIMIENTOS_ANULAR');
GO

-- Se concede a los roles que ya administran el sistema; el resto se asigna a mano
INSERT INTO dbo.[rol_permiso] ([rol_id], [permiso_id])
SELECT rp.[rol_id], nuevo.[id]
FROM dbo.[rol_permiso] rp
INNER JOIN dbo.[permisos] p     ON p.[id] = rp.[permiso_id] AND p.[codigo] = N'CONFIGURACION_VER'
CROSS JOIN dbo.[permisos] nuevo
WHERE nuevo.[codigo] = N'MOVIMIENTOS_ANULAR'
  AND NOT EXISTS (SELECT 1 FROM dbo.[rol_permiso] x
                  WHERE x.[rol_id] = rp.[rol_id] AND x.[permiso_id] = nuevo.[id]);
GO

-- ---------------------------------------------------------------------
-- Hasta cuando se puede anular. Pasado el plazo se corrige con un
-- ajuste de inventario, que es lo honesto.
-- ---------------------------------------------------------------------
INSERT INTO dbo.[configuracion] ([clave], [valor], [tipo], [grupo], [descripcion], [fecha_creacion])
SELECT N'anulacion.horas_limite', N'48', N'NUMERO', N'ALMACEN',
       N'Horas que un documento confirmado sigue siendo anulable', SYSDATETIME()
WHERE NOT EXISTS (SELECT 1 FROM dbo.[configuracion] WHERE [clave] = N'anulacion.horas_limite');
GO
