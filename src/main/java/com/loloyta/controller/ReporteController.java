package com.loloyta.controller;

import com.loloyta.dto.ProductoGastoDto;
import com.loloyta.service.MovimientoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;

@RestController
@RequestMapping("/api/reportes")
public class ReporteController {

    @Autowired
    private MovimientoService movimientoService;

    @GetMapping("/gastos-productos")
    public ResponseEntity<?> gastosPorProducto(
            @RequestParam(required = false) String fechaDesde,
            @RequestParam(required = false) String fechaHasta,
            @RequestParam(required = false) String productoNombre,
            @RequestParam(required = false) String almacenId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        try {
            // Asignamos comodines de fecha para que PostgreSQL nunca reciba "null"
            LocalDateTime desde = parseFecha(fechaDesde, false);
            if (desde == null) {
                desde = LocalDateTime.of(1970, 1, 1, 0, 0);
            }

            LocalDateTime hasta = parseFecha(fechaHasta, true);
            if (hasta == null) {
                hasta = LocalDateTime.of(2100, 12, 31, 23, 59, 59);
            }

            if (productoNombre == null || productoNombre.equals("null")) {
                productoNombre = "";
            }

            // Mantenemos null para el almacén, ya que los IDs numéricos no causan el error "bytea"
            Long idAlmacen = null;
            if (almacenId != null && !almacenId.trim().isEmpty() && !almacenId.equals("null")) {
                idAlmacen = Long.valueOf(almacenId);
            }

            Page<ProductoGastoDto> resultado = movimientoService.listarGastosPorProducto(desde, hasta, productoNombre, idAlmacen, PageRequest.of(page, size));
            return ResponseEntity.ok(resultado);

        } catch (Exception e) {
            // ¡Esto atrapará el error y lo imprimirá con rojo en tu terminal de IntelliJ!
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