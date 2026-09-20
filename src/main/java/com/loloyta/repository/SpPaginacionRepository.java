package com.loloyta.repository;

import com.loloyta.dto.PaginaDto;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.PreparedStatementCreator;
import org.springframework.stereotype.Repository;

import java.nio.charset.StandardCharsets;
import java.sql.CallableStatement;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Puente unico hacia los procedimientos almacenados de SQL Server
 * (src/main/resources/db/migration/R__procedimientos_almacenados.sql).
 *
 * Cada SP de listado devuelve las columnas de la pagina mas total_registros, de modo
 * que una sola llamada resuelve datos y conteo. Aqui se separa ese total, se pasan los
 * nombres de columna a camelCase y se arma el {@link PaginaDto} que consume el front.
 */
@Repository
public class SpPaginacionRepository {

    /** Tope defensivo: por muy grande que sea la pantalla, no se piden mas filas que esto. */
    public static final int MAX_SIZE = 200;

    private static final String COLUMNA_TOTAL = "totalRegistros";

    /** Error de SQL Server "Could not find stored procedure". */
    private static final int SP_INEXISTENTE = 2812;

    /** Los nombres de SP vienen del codigo, nunca del usuario: aun asi se valida su forma. */
    private static final Pattern NOMBRE_SP = Pattern.compile("sp_[a-z0-9_]+");

    @Autowired
    private JdbcTemplate jdbcTemplate;

    /**
     * Ejecuta un SP de listado paginado. A los parametros indicados se les agregan,
     * al final y en ese orden, @p_limit y @p_offset.
     */
    public PaginaDto<Map<String, Object>> paginar(String procedimiento, int page, int size, Object... parametros) {
        int sizeSeguro = Math.max(1, Math.min(size, MAX_SIZE));
        int pageSegura = Math.max(0, page);

        Object[] argumentos = new Object[parametros.length + 2];
        System.arraycopy(parametros, 0, argumentos, 0, parametros.length);
        argumentos[parametros.length] = sizeSeguro;
        argumentos[parametros.length + 1] = pageSegura * sizeSeguro;

        List<Map<String, Object>> filas = ejecutar(procedimiento, argumentos);

        long total = 0;
        if (!filas.isEmpty()) {
            Object valor = filas.get(0).get(COLUMNA_TOTAL);
            total = (valor instanceof Number n) ? n.longValue() : 0;
        }

        List<Map<String, Object>> contenido = filas.stream()
                .peek(fila -> fila.remove(COLUMNA_TOTAL))
                .collect(Collectors.toList());

        return new PaginaDto<>(contenido, pageSegura, sizeSeguro, total);
    }

    /** Ejecuta un SP que devuelve una lista sin paginar (series de grafico, rankings). */
    public List<Map<String, Object>> listar(String procedimiento, Object... parametros) {
        return ejecutar(procedimiento, parametros);
    }

    /** Ejecuta un SP de resumen que devuelve una sola fila de indicadores. */
    public Map<String, Object> fila(String procedimiento, Object... parametros) {
        List<Map<String, Object>> filas = ejecutar(procedimiento, parametros);
        return filas.isEmpty() ? Map.of() : filas.get(0);
    }

    private List<Map<String, Object>> ejecutar(String procedimiento, Object[] parametros) {
        if (!NOMBRE_SP.matcher(procedimiento).matches()) {
            throw new IllegalArgumentException("Nombre de procedimiento no valido: " + procedimiento);
        }
        String placeholders = String.join(", ", Collections.nCopies(parametros.length, "?"));
        String sql = "{call dbo." + procedimiento + "(" + placeholders + ")}";

        PreparedStatementCreator llamada = conexion -> {
            CallableStatement sentencia = conexion.prepareCall(sql);
            for (int i = 0; i < parametros.length; i++) {
                asignar(sentencia, i + 1, parametros[i]);
            }
            return sentencia;
        };

        try {
            return jdbcTemplate.query(llamada, (rs, filaNum) -> {
                var meta = rs.getMetaData();
                Map<String, Object> fila = new LinkedHashMap<>();
                for (int i = 1; i <= meta.getColumnCount(); i++) {
                    fila.put(aCamelCase(meta.getColumnLabel(i)), normalizar(rs.getObject(i)));
                }
                return fila;
            });

        } catch (DataAccessException e) {
            if (e.getMostSpecificCause() instanceof SQLException causa && causa.getErrorCode() == SP_INEXISTENTE) {
                throw new IllegalStateException(
                        "El procedimiento almacenado " + procedimiento + " no esta instalado en la base de datos. "
                                + "Flyway lo crea al iniciar la aplicacion (R__procedimientos_almacenados.sql).", e);
            }
            throw e;
        }
    }

    /**
     * Un parametro nulo se envia como NVARCHAR nulo: SQL Server lo convierte sin problema
     * al tipo real del parametro (DATETIME2, BIGINT, INT...).
     */
    private static void asignar(PreparedStatement sentencia, int indice, Object valor) throws SQLException {
        if (valor == null) {
            sentencia.setNull(indice, Types.NVARCHAR);
        } else if (valor instanceof String texto) {
            sentencia.setNString(indice, texto);
        } else {
            sentencia.setObject(indice, valor);
        }
    }

    /** total_registros -> totalRegistros */
    private String aCamelCase(String columna) {
        if (columna == null || !columna.contains("_")) return columna;

        StringBuilder sb = new StringBuilder(columna.length());
        boolean mayuscula = false;
        for (char c : columna.toCharArray()) {
            if (c == '_') {
                mayuscula = true;
            } else {
                sb.append(mayuscula ? Character.toUpperCase(c) : Character.toLowerCase(c));
                mayuscula = false;
            }
        }
        return sb.toString();
    }

    /**
     * El driver de SQL Server entrega DATETIME2 como java.sql.Timestamp y DATE como
     * java.sql.Date: se pasan a java.time para que el JSON lleve fechas ISO locales
     * ("2026-09-12T18:30:00" y "2026-09-12"), sin conversiones de zona horaria.
     */
    private Object normalizar(Object valor) {
        if (valor instanceof java.sql.Timestamp marca) return marca.toLocalDateTime();
        if (valor instanceof java.sql.Date dia) return dia.toLocalDate();
        if (valor instanceof byte[] bytes) {
            if (bytes.length == 1) return bytes[0] != 0;
            return new String(bytes, StandardCharsets.UTF_8);
        }
        return valor;
    }

    /** Utilidad para los controladores: convierte "" y "null" en null real. */
    public static String textoOpcional(String valor) {
        if (valor == null) return "";
        String limpio = valor.trim();
        return ("null".equalsIgnoreCase(limpio)) ? "" : limpio;
    }

    /** Utilidad para los controladores: id opcional -> 0 significa "todos". */
    public static long idOpcional(Long valor) {
        return valor == null ? 0L : valor;
    }

    public static List<Map<String, Object>> vacio() {
        return new ArrayList<>();
    }
}
