package com.loloyta.controller;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;

import com.loloyta.dto.PaginaDto;
import com.loloyta.repository.SpPaginacionRepository;
import com.loloyta.service.AutorizacionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;

import com.loloyta.model.Venta;
import com.loloyta.repository.VentaRepository;

@Controller
@RequestMapping("/ventas-restaurante")
public class VentaRestauranteController {

    @Autowired
    private VentaRepository ventaRepository;

    @Autowired
    private AutorizacionService autorizacionService;

    @Autowired
    private SpPaginacionRepository spPaginacion;

    /** Vista (fragmento) del reporte de ventas del restaurante. */
    @GetMapping
    public String verVentas() {
        autorizacionService.validarPermiso("VENTAS_VER");
        return "ventas";
    }

    /** Listado paginado desde sp_ventas_paginado. */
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
                inicioDelDia(desde), finDelDia(hasta),
                SpPaginacionRepository.textoOpcional(busqueda),
                mesa == null ? 0 : mesa);
    }

    /** Indicadores del periodo filtrado (total vendido, ticket promedio, etc.). */
    @GetMapping("/resumen")
    @ResponseBody
    public Map<String, Object> resumen(
            @RequestParam(required = false) String desde,
            @RequestParam(required = false) String hasta,
            @RequestParam(required = false) String busqueda,
            @RequestParam(required = false) Integer mesa) {

        autorizacionService.validarPermiso("VENTAS_VER");
        return spPaginacion.fila("sp_ventas_resumen",
                inicioDelDia(desde), finDelDia(hasta),
                SpPaginacionRepository.textoOpcional(busqueda),
                mesa == null ? 0 : mesa);
    }

    /** Serie diaria para el grafico de evolucion. */
    @GetMapping("/por-dia")
    @ResponseBody
    public List<Map<String, Object>> porDia(
            @RequestParam(required = false) String desde,
            @RequestParam(required = false) String hasta,
            @RequestParam(required = false) String busqueda,
            @RequestParam(required = false) Integer mesa) {

        autorizacionService.validarPermiso("VENTAS_VER");
        return spPaginacion.listar("sp_ventas_por_dia",
                inicioDelDia(desde), finDelDia(hasta),
                SpPaginacionRepository.textoOpcional(busqueda),
                mesa == null ? 0 : mesa);
    }

    /** Ranking de los platillos que mas facturan en el periodo. */
    @GetMapping("/top-productos")
    @ResponseBody
    public List<Map<String, Object>> topProductos(
            @RequestParam(required = false) String desde,
            @RequestParam(required = false) String hasta,
            @RequestParam(required = false) Integer mesa,
            @RequestParam(defaultValue = "8") int limite) {

        autorizacionService.validarPermiso("VENTAS_VER");
        return spPaginacion.listar("sp_ventas_top_productos",
                inicioDelDia(desde), finDelDia(hasta),
                mesa == null ? 0 : mesa, limite);
    }

    /** Mesas con ventas registradas, para el selector de filtro. */
    @GetMapping("/mesas")
    @ResponseBody
    public List<Integer> mesasConVentas() {
        autorizacionService.validarPermiso("VENTAS_VER");
        return ventaRepository.findAll().stream()
                .map(Venta::getNumeroMesa)
                .distinct()
                .sorted()
                .toList();
    }

    @PostMapping("/registrar")
    @ResponseBody
    public ResponseEntity<?> registrarVentas(@RequestBody List<Venta> ventas) {
        try {
            for (Venta venta : ventas) {
                venta.setFecha(LocalDateTime.now());
                ventaRepository.save(venta);
            }
            return ResponseEntity.ok().build();
        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Error al registrar ventas");
        }
    }

    // ---- fechas: el front manda yyyy-MM-dd; null significa "sin limite" ----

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
