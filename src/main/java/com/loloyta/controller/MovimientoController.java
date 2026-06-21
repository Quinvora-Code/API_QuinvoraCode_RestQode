package com.loloyta.controller;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.web.bind.annotation.*;

import com.loloyta.dto.MovimientoDetalleDto;
import com.loloyta.dto.MovimientoResumenDto;
import com.loloyta.model.Movimiento;
import com.loloyta.service.MovimientoService;

@RestController
@RequestMapping("/api/movimientos")
public class MovimientoController {

    @Autowired
    private MovimientoService service;

    @GetMapping
    public List<Movimiento> listar() {
        return service.listar();
    }

   
    @GetMapping("/resumen")
    public Page<MovimientoResumenDto> resumen(@RequestParam(required = false) String tipo,
                                              @RequestParam(required = false) String fechaDesde,
                                              @RequestParam(required = false) String fechaHasta,
                                              @RequestParam(defaultValue = "0") int page,
                                              @RequestParam(defaultValue = "10") int size) {
        LocalDateTime desde = parseFecha(fechaDesde, false);
        LocalDateTime hasta = parseFecha(fechaHasta, true);

        return service.listarResumenFiltrado(tipo, desde, hasta, PageRequest.of(page, size));
    }

    private LocalDateTime parseFecha(String valor, boolean esHasta) {
        if (valor == null || valor.isBlank()) {
            return null;
        }

        try {
            return LocalDateTime.parse(valor.trim());
        } catch (DateTimeParseException ignored) {
            try {
                LocalDate fecha = LocalDate.parse(valor.trim());
                return esHasta ? fecha.atTime(LocalTime.MAX) : fecha.atStartOfDay();
            } catch (DateTimeParseException ex) {
                throw new IllegalArgumentException("Formato de fecha inválido: " + valor, ex);
            }
        }
    }
    
    @GetMapping("/detalle/{referencia}")
    public MovimientoDetalleDto detalle(@PathVariable String referencia) {
        return service.obtenerDetallePorReferencia(referencia);
    }
    
    @GetMapping("/detalle")
    public String detalleMovimiento() {
        return "detalle-movimiento";
    }
}