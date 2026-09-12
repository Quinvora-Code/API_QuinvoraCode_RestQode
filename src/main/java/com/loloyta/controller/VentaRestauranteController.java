package com.loloyta.controller;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;

import com.loloyta.dto.PaginaDto;
import com.loloyta.model.MesaRestaurante;
import com.loloyta.repository.MesaRestauranteRepository;
import com.loloyta.repository.SpPaginacionRepository;
import com.loloyta.service.AutorizacionService;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;

/** Reporte de ventas: lee de las cuentas cobradas (pedidos cerrados). */
@Controller
@RequestMapping("/ventas-restaurante")
public class VentaRestauranteController {

    private final MesaRestauranteRepository mesaRepository;
    private final AutorizacionService autorizacionService;
    private final SpPaginacionRepository spPaginacion;

    public VentaRestauranteController(MesaRestauranteRepository mesaRepository, AutorizacionService autorizacionService,
                                      SpPaginacionRepository spPaginacion) {
        this.mesaRepository = mesaRepository;
        this.autorizacionService = autorizacionService;
        this.spPaginacion = spPaginacion;
    }

    @GetMapping
    public String verVentas() {
        autorizacionService.validarPermiso("VENTAS_VER");
        return "ventas";
    }

    @GetMapping("/paginado")
    @ResponseBody
    public PaginaDto<Map<String, Object>> paginado(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String desde,
            @RequestParam(required = false) String hasta,
            @RequestParam(required = false) String busqueda,
            @RequestParam(required = false) Integer mesa) {
        autorizacionService.validarPermiso("VENTAS_VER");
        return spPaginacion.paginar("sp_ventas_paginado", page, size,
                inicioDelDia(desde), finDelDia(hasta), SpPaginacionRepository.textoOpcional(busqueda), mesa == null ? 0 : mesa);
    }

    @GetMapping("/resumen")
    @ResponseBody
    public Map<String, Object> resumen(@RequestParam(required = false) String desde, @RequestParam(required = false) String hasta,
                                       @RequestParam(required = false) String busqueda, @RequestParam(required = false) Integer mesa) {
        autorizacionService.validarPermiso("VENTAS_VER");
        return spPaginacion.fila("sp_ventas_resumen",
                inicioDelDia(desde), finDelDia(hasta), SpPaginacionRepository.textoOpcional(busqueda), mesa == null ? 0 : mesa);
    }

    @GetMapping("/por-dia")
    @ResponseBody
    public List<Map<String, Object>> porDia(@RequestParam(required = false) String desde, @RequestParam(required = false) String hasta,
                                            @RequestParam(required = false) String busqueda, @RequestParam(required = false) Integer mesa) {
        autorizacionService.validarPermiso("VENTAS_VER");
        return spPaginacion.listar("sp_ventas_por_dia",
                inicioDelDia(desde), finDelDia(hasta), SpPaginacionRepository.textoOpcional(busqueda), mesa == null ? 0 : mesa);
    }

    @GetMapping("/top-productos")
    @ResponseBody
    public List<Map<String, Object>> topProductos(@RequestParam(required = false) String desde, @RequestParam(required = false) String hasta,
                                                  @RequestParam(required = false) Integer mesa, @RequestParam(defaultValue = "8") int limite) {
        autorizacionService.validarPermiso("VENTAS_VER");
        return spPaginacion.listar("sp_ventas_top_productos", inicioDelDia(desde), finDelDia(hasta), mesa == null ? 0 : mesa, limite);
    }

    @GetMapping("/mesas")
    @ResponseBody
    public List<Integer> mesas() {
        autorizacionService.validarPermiso("VENTAS_VER");
        return mesaRepository.findByActivoTrueOrderByNumeroAsc().stream().map(MesaRestaurante::getNumero).toList();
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
