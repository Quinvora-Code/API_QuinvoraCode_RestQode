package com.loloyta.controller;

import com.loloyta.dto.ProductoGastoDto;
import com.loloyta.service.MovimientoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Page;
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
    public Page<ProductoGastoDto> gastosPorProducto(@RequestParam(required = false) String fechaDesde,
                                                   @RequestParam(required = false) String fechaHasta,
                                                   @RequestParam(required = false) String productoNombre,
                                                   @RequestParam(required = false) Long almacenId,
                                                   @RequestParam(defaultValue = "0") int page,
                                                   @RequestParam(defaultValue = "10") int size) {
        LocalDateTime desde = parseFecha(fechaDesde, false);
        LocalDateTime hasta = parseFecha(fechaHasta, true);

        return movimientoService.listarGastosPorProducto(desde, hasta, productoNombre, almacenId, PageRequest.of(page, size));
    }

    private LocalDateTime parseFecha(String valor, boolean esHasta) {
        if (valor == null || valor.isBlank()) return null;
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
