package com.loloyta.controller;

import com.loloyta.dto.PaginaDto;
import com.loloyta.repository.SpPaginacionRepository;
import com.loloyta.service.AutorizacionService;
import com.loloyta.service.RecetaService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Centro de Reportes: un solo punto de entrada para todos los reportes
 * operativos del sistema. Cada tipo de reporte resuelve su pagina y sus
 * indicadores con procedimientos almacenados (R__procedimientos_almacenados.sql),
 * salvo la rentabilidad, que se calcula con el costeo de recetas.
 */
@RestController
@RequestMapping("/api/reportes/centro")
public class ReporteCentroController {

    /** Sin este permiso no se entra al centro de reportes, tenga lo que tenga el rol. */
    private static final String PERMISO_BASE = "REPORTES_VER";

    @Autowired
    private SpPaginacionRepository spPaginacion;

    @Autowired
    private AutorizacionService autorizacionService;

    @Autowired
    private RecetaService recetaService;

    /** Catalogo de reportes disponibles: alimenta el selector de la vista. */
    @GetMapping("/catalogo")
    public List<Map<String, Object>> catalogo() {
        autorizacionService.validarPermiso(PERMISO_BASE);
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
                        "usaFechas", true),
                Map.of("id", "pagos",
                        "nombre", "Cobros por metodo de pago",
                        "descripcion", "Lo cobrado por dia en efectivo, tarjeta, Yape, Plin y otros.",
                        "icono", "bi-credit-card",
                        "usaFechas", true),
                Map.of("id", "rentabilidad",
                        "nombre", "Rentabilidad de platillos",
                        "descripcion", "Costo por porcion segun receta, precio de venta y margen.",
                        "icono", "bi-pie-chart",
                        "usaFechas", false));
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

        // Entrar al centro de reportes y ver ese reporte en concreto son dos
        // permisos distintos: hacen falta los dos.
        autorizacionService.validarPermiso(PERMISO_BASE);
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

            case "pagos" -> spPaginacion.paginar("sp_reporte_pagos_paginado", page, size,
                    inicio, fin, texto);

            case "rentabilidad" -> paginarRentabilidad(page, size, texto);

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

        // Entrar al centro de reportes y ver ese reporte en concreto son dos
        // permisos distintos: hacen falta los dos.
        autorizacionService.validarPermiso(PERMISO_BASE);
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

            case "pagos" -> spPaginacion.fila("sp_reporte_pagos_resumen", inicio, fin);

            case "rentabilidad" -> resumenRentabilidad(texto);

            default -> throw new IllegalStateException("Tipo de reporte no reconocido: " + tipo);
        };
    }

    private String permisoDe(String tipo) {
        return switch (tipo) {
            case "ventas" -> "VENTAS_VER";
            case "mermas" -> "MERMAS_VER";
            case "movimientos" -> "MOVIMIENTOS_VER";
            case "pagos" -> "CAJA_VER";
            case "rentabilidad" -> "CARTA_VER";
            default -> "STOCK_VER";
        };
    }

    /** Fila plana por platillo (sin el detalle de ingredientes), filtrada por nombre. */
    private List<Map<String, Object>> filasRentabilidad(String texto) {
        String filtro = texto == null ? "" : texto.toLowerCase(Locale.ROOT);
        return recetaService.rentabilidadCarta().stream()
                .filter(f -> filtro.isEmpty()
                        || String.valueOf(f.get("cartaNombre")).toLowerCase(Locale.ROOT).contains(filtro))
                .map(f -> {
                    Map<String, Object> fila = new LinkedHashMap<>();
                    fila.put("cartaNombre", f.get("cartaNombre"));
                    fila.put("tieneReceta", f.get("tieneReceta"));
                    fila.put("precioVenta", f.get("precioVenta"));
                    fila.put("costoPorcion", f.get("costoPorcion"));
                    fila.put("margen", f.get("margen"));
                    fila.put("margenPorcentaje", f.get("margenPorcentaje"));
                    return fila;
                })
                .toList();
    }

    private PaginaDto<Map<String, Object>> paginarRentabilidad(int page, int size, String texto) {
        List<Map<String, Object>> filas = filasRentabilidad(texto);
        int tamano = Math.max(1, Math.min(size, 200));
        int desde = Math.min(Math.max(0, page) * tamano, filas.size());
        int hasta = Math.min(desde + tamano, filas.size());
        return new PaginaDto<>(filas.subList(desde, hasta), Math.max(0, page), tamano, filas.size());
    }

    private Map<String, Object> resumenRentabilidad(String texto) {
        List<Map<String, Object>> filas = filasRentabilidad(texto);
        List<Map<String, Object>> conReceta = filas.stream()
                .filter(f -> Boolean.TRUE.equals(f.get("tieneReceta"))).toList();

        BigDecimal margenPromedio = conReceta.isEmpty() ? BigDecimal.ZERO
                : conReceta.stream().map(f -> (BigDecimal) f.get("margenPorcentaje"))
                        .reduce(BigDecimal.ZERO, BigDecimal::add)
                        .divide(BigDecimal.valueOf(conReceta.size()), 1, RoundingMode.HALF_UP);

        Map<String, Object> resumen = new LinkedHashMap<>();
        resumen.put("platillos", filas.size());
        resumen.put("conReceta", conReceta.size());
        resumen.put("sinReceta", filas.size() - conReceta.size());
        resumen.put("margenPromedio", margenPromedio);
        return resumen;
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
