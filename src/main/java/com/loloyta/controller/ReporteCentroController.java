package com.loloyta.controller;

import com.loloyta.dto.PaginaDto;
import com.loloyta.repository.SpPaginacionRepository;
import com.loloyta.service.AutorizacionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;

/**
 * Centro de Reportes: un solo punto de entrada para todos los reportes
 * operativos del sistema. Cada tipo de reporte resuelve su pagina y sus
 * indicadores con procedimientos almacenados (db/procedures.sql).
 */
@RestController
@RequestMapping("/api/reportes/centro")
public class ReporteCentroController {

    @Autowired
    private SpPaginacionRepository spPaginacion;

    @Autowired
    private AutorizacionService autorizacionService;

    /** Catalogo de reportes disponibles: alimenta el selector de la vista. */
    @GetMapping("/catalogo")
    public List<Map<String, Object>> catalogo() {
        return List.of(
                Map.of("id", "inventario",
                        "nombre", "Inventario valorizado",
                        "descripcion", "Existencias por almacen con su valor y situacion de stock.",
                        "icono", "bi-boxes",
                        "usaFechas", false),
                Map.of("id", "movimientos",
                        "nombre", "Movimientos de almacen",
                        "descripcion", "Ingresos, salidas y traspasos valorizados del periodo.",
                        "icono", "bi-arrow-left-right",
                        "usaFechas", true),
                Map.of("id", "gastos",
                        "nombre", "Gastos por producto",
                        "descripcion", "Consumo valorizado de las salidas por producto y almacen.",
                        "icono", "bi-cash-coin",
                        "usaFechas", true),
                Map.of("id", "mermas",
                        "nombre", "Mermas y perdidas",
                        "descripcion", "Producto perdido por mermas y su impacto economico.",
                        "icono", "bi-trash3",
                        "usaFechas", true),
                Map.of("id", "ventas",
                        "nombre", "Ventas del restaurante",
                        "descripcion", "Platillos vendidos por periodo, mesa y ticket promedio.",
                        "icono", "bi-receipt",
                        "usaFechas", true));
    }

    @GetMapping("/{tipo}/datos")
    public PaginaDto<Map<String, Object>> datos(
            @PathVariable String tipo,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String desde,
            @RequestParam(required = false) String hasta,
            @RequestParam(required = false) Long almacenId,
            @RequestParam(required = false) String busqueda,
            @RequestParam(required = false) String subtipo) {

        autorizacionService.validarPermiso(permisoDe(tipo));

        LocalDateTime inicio = inicioDelDia(desde);
        LocalDateTime fin = finDelDia(hasta);
        String texto = SpPaginacionRepository.textoOpcional(busqueda);
        long almacen = SpPaginacionRepository.idOpcional(almacenId);

        return switch (tipo) {
            case "inventario" -> spPaginacion.paginar("sp_reporte_inventario_paginado", page, size,
                    almacen, texto);

            case "movimientos" -> spPaginacion.paginar("sp_reporte_movimientos_paginado", page, size,
                    inicio, fin, SpPaginacionRepository.textoOpcional(subtipo), almacen, texto);

            case "gastos" -> spPaginacion.paginar("sp_gastos_productos_paginado", page, size,
                    inicio, fin, texto, almacen);

            case "mermas" -> spPaginacion.paginar("sp_reporte_mermas_paginado", page, size,
                    inicio, fin, almacen, texto);

            case "ventas" -> spPaginacion.paginar("sp_ventas_paginado", page, size,
                    inicio, fin, texto, 0);

            default -> throw new IllegalStateException("Tipo de reporte no reconocido: " + tipo);
        };
    }

    @GetMapping("/{tipo}/resumen")
    public Map<String, Object> resumen(
            @PathVariable String tipo,
            @RequestParam(required = false) String desde,
            @RequestParam(required = false) String hasta,
            @RequestParam(required = false) Long almacenId,
            @RequestParam(required = false) String busqueda,
            @RequestParam(required = false) String subtipo) {

        autorizacionService.validarPermiso(permisoDe(tipo));

        LocalDateTime inicio = inicioDelDia(desde);
        LocalDateTime fin = finDelDia(hasta);
        String texto = SpPaginacionRepository.textoOpcional(busqueda);
        long almacen = SpPaginacionRepository.idOpcional(almacenId);

        return switch (tipo) {
            case "inventario" -> spPaginacion.fila("sp_reporte_inventario_resumen", almacen, texto);

            case "movimientos" -> spPaginacion.fila("sp_reporte_movimientos_resumen",
                    inicio, fin, SpPaginacionRepository.textoOpcional(subtipo), almacen, texto);

            case "gastos" -> spPaginacion.fila("sp_reporte_gastos_resumen", inicio, fin, texto, almacen);

            // Las mermas son movimientos de tipo MERMA: se reutiliza su resumen
            case "mermas" -> spPaginacion.fila("sp_reporte_movimientos_resumen",
                    inicio, fin, "MERMA", almacen, texto);

            case "ventas" -> spPaginacion.fila("sp_ventas_resumen", inicio, fin, texto, 0);

            default -> throw new IllegalStateException("Tipo de reporte no reconocido: " + tipo);
        };
    }

    private String permisoDe(String tipo) {
        return switch (tipo) {
            case "ventas" -> "VENTAS_VER";
            case "mermas" -> "MERMAS_VER";
            case "movimientos" -> "MOVIMIENTOS_VER";
            default -> "STOCK_VER";
        };
    }

    private LocalDateTime inicioDelDia(String fecha) {
        LocalDate dia = parsear(fecha);
        return dia == null ? null : dia.atStartOfDay();
    }

    private LocalDateTime finDelDia(String fecha) {
        LocalDate dia = parsear(fecha);
        return dia == null ? null : dia.atTime(23, 59, 59);
    }

    private LocalDate parsear(String fecha) {
        if (fecha == null || fecha.isBlank() || "null".equalsIgnoreCase(fecha)) return null;
        try {
            return LocalDate.parse(fecha);
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}
