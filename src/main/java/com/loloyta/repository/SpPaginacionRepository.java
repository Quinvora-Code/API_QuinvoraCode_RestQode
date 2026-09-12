package com.loloyta.repository;

import com.loloyta.dto.PaginaDto;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.BadSqlGrammarException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Puente unico hacia los procedimientos almacenados de paginacion
 * (src/main/resources/db/procedures.sql).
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

    @Autowired
    private JdbcTemplate jdbcTemplate;

    /**
     * Ejecuta un SP de listado paginado. A los parametros indicados se les agregan,
     * al final y en ese orden, p_limit y p_offset.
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
        String placeholders = String.join(", ", java.util.Collections.nCopies(parametros.length, "?"));
        String sql = "CALL " + procedimiento + "(" + placeholders + ")";

        try {
            return jdbcTemplate.query(sql, (rs, filaNum) -> {
                var meta = rs.getMetaData();
                Map<String, Object> fila = new LinkedHashMap<>();
                for (int i = 1; i <= meta.getColumnCount(); i++) {
                    fila.put(aCamelCase(meta.getColumnLabel(i)), normalizar(rs.getObject(i)));
                }
                return fila;
            }, parametros);

        } catch (BadSqlGrammarException e) {
            throw new IllegalStateException(
                    "El procedimiento almacenado " + procedimiento + " no esta instalado en la base de datos. "
                            + "Ejecuta el script src/main/resources/db/procedures.sql", e);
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

    /** MySQL devuelve BIT(1) como byte[] en algunos drivers: lo pasamos a boolean. */
    private Object normalizar(Object valor) {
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
