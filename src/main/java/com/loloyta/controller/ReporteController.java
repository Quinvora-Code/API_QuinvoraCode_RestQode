package com.loloyta.controller;

import com.loloyta.dto.PaginaDto;
import com.loloyta.repository.SpPaginacionRepository;
import com.loloyta.service.AutorizacionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.Map;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;

@RestController
@RequestMapping("/api/reportes")
public class ReporteController {

    @Autowired
    private SpPaginacionRepository spPaginacion;

    @Autowired
    private AutorizacionService autorizacionService;

    @GetMapping("/gastos-productos")
    public ResponseEntity<?> gastosPorProducto(
            @RequestParam(required = false) String fechaDesde,
            @RequestParam(required = false) String fechaHasta,
            @RequestParam(required = false) String productoNombre,
            @RequestParam(required = false) String almacenId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        autorizacionService.validarPermiso("GASTOSPRODUCTOS_VER");

        try {
            LocalDateTime desde = parseFecha(fechaDesde, false);
            if (desde == null) {
                desde = LocalDateTime.of(1970, 1, 1, 0, 0);
            }

            LocalDateTime hasta = parseFecha(fechaHasta, true);
            if (hasta == null) {
                hasta = LocalDateTime.of(2100, 12, 31, 23, 59, 59);
            }

            if (productoNombre == null || productoNombre.trim().isEmpty() || productoNombre.equals("null")) {
                productoNombre = "TODOS";
            }

            Long idAlmacen = 0L;
            if (almacenId != null && !almacenId.trim().isEmpty() && !almacenId.equals("null")) {
                idAlmacen = Long.valueOf(almacenId);
            }

            PaginaDto<Map<String, Object>> resultado = spPaginacion.paginar(
                    "sp_gastos_productos_paginado", page, size,
                    desde, hasta,
                    "TODOS".equals(productoNombre) ? "" : productoNombre,
                    idAlmacen);

            resultado.getContent().forEach(fila -> {
                fila.put("totalGasto", fila.remove("gastoTotal"));
                fila.put("totalCantidad", fila.remove("cantidadSalida"));
            });

            return ResponseEntity.ok(resultado);

        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.badRequest().body("ERROR DEL SERVIDOR: " + e.getMessage());
        }
    }

    @GetMapping("/gastos-proveedores")
    public ResponseEntity<?> gastosPorProveedor(
            @RequestParam(required = false) String fechaDesde,
            @RequestParam(required = false) String fechaHasta,
            @RequestParam(required = false) Long proveedorId,
            @RequestParam(required = false) String almacenId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        autorizacionService.validarPermiso("GASTOSPROVEEDORES_VER");

        try {
            LocalDateTime desde = parseFecha(fechaDesde, false);
            if (desde == null) {
                desde = LocalDateTime.of(1970, 1, 1, 0, 0);
            }

            LocalDateTime hasta = parseFecha(fechaHasta, true);
            if (hasta == null) {
                hasta = LocalDateTime.of(2100, 12, 31, 23, 59, 59);
            }

            Long idAlmacen = 0L;
            if (almacenId != null && !almacenId.trim().isEmpty() && !almacenId.equals("null")) {
                idAlmacen = Long.valueOf(almacenId);
            }

            PaginaDto<Map<String, Object>> resultado = spPaginacion.paginar(
                    "sp_gastos_proveedor_paginado", page, size,
                    desde, hasta,
                    SpPaginacionRepository.idOpcional(proveedorId),
                    idAlmacen);

            resultado.getContent().forEach(fila -> {
                fila.put("totalGasto", fila.remove("gastoTotal"));
                fila.put("vecesCompradas", fila.getOrDefault("vecesCompradas", fila.get("veces_compradas")));
                fila.put("productosAfectados", fila.getOrDefault("productosAfectados", fila.get("productos_afectados")));
            });

            return ResponseEntity.ok(resultado);

        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.badRequest().body("ERROR DEL SERVIDOR: " + e.getMessage());
        }
    }

    private LocalDateTime parseFecha(String valor, boolean esHasta) {
        if (valor == null || valor.isBlank() || valor.equals("null")) return null;
        try {
            return LocalDateTime.parse(valor.trim());
        } catch (DateTimeParseException ignored) {
            try {
                LocalDate d = LocalDate.parse(valor.trim());
                return esHasta ? d.atTime(LocalTime.MAX) : d.atStartOfDay();
            } catch (DateTimeParseException ex) {
                throw new IllegalArgumentException("Formato de fecha inválido: " + valor, ex);
            }
        }
    }
}