package com.loloyta.controller;

import com.loloyta.model.ConversionUnidad;
import com.loloyta.model.UnidadMedida;
import com.loloyta.service.AutorizacionService;
import com.loloyta.service.UnidadMedidaService;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/unidades")
public class UnidadMedidaController {

    private final UnidadMedidaService service;
    private final AutorizacionService autorizacionService;

    public UnidadMedidaController(UnidadMedidaService service, AutorizacionService autorizacionService) {
        this.service = service;
        this.autorizacionService = autorizacionService;
    }

    /** Lo usan los formularios de productos y recetas: no exige permiso de administracion. */
    @GetMapping
    public List<UnidadMedida> listar(@RequestParam(defaultValue = "false") boolean soloActivas) {
        return service.listar(soloActivas);
    }

    @PostMapping
    public UnidadMedida guardar(@RequestBody UnidadMedida datos) {
        autorizacionService.validarPermiso("UNIDADES_VER");
        return service.guardar(datos);
    }

    @GetMapping("/conversiones")
    public List<ConversionUnidad> conversiones() {
        return service.listarConversiones();
    }

    @PostMapping("/conversiones")
    public ConversionUnidad guardarConversion(@RequestBody Map<String, Object> cuerpo) {
        autorizacionService.validarPermiso("UNIDADES_VER");
        return service.guardarConversion(
                aLong(cuerpo.get("id")),
                aLong(cuerpo.get("unidadOrigenId")),
                aLong(cuerpo.get("unidadDestinoId")),
                cuerpo.get("factor") == null ? null : new BigDecimal(cuerpo.get("factor").toString()),
                aLong(cuerpo.get("productoId")));
    }

    @DeleteMapping("/conversiones/{id}")
    public Map<String, String> eliminarConversion(@PathVariable Long id) {
        autorizacionService.validarPermiso("UNIDADES_VER");
        service.eliminarConversion(id);
        return Map.of("mensaje", "Conversion eliminada");
    }

    /** Prueba rapida de una conversion desde la vista. */
    @GetMapping("/convertir")
    public Map<String, Object> convertir(@RequestParam BigDecimal cantidad, @RequestParam Long origenId,
                                         @RequestParam Long destinoId, @RequestParam(required = false) Long productoId) {
        return Map.of("resultado", service.convertir(cantidad, origenId, destinoId, productoId));
    }

    private static Long aLong(Object valor) {
        if (valor == null || valor.toString().isBlank()) return null;
        return Long.valueOf(valor.toString());
    }
}
