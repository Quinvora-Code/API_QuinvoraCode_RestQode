package com.loloyta.controller;

import com.loloyta.service.AutorizacionService;
import com.loloyta.service.RecetaService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/recetas")
public class RecetaController {

    private final RecetaService recetaService;
    private final AutorizacionService autorizacionService;

    public RecetaController(RecetaService recetaService, AutorizacionService autorizacionService) {
        this.recetaService = recetaService;
        this.autorizacionService = autorizacionService;
    }

    @GetMapping("/carta/{cartaId}")
    public Map<String, Object> ficha(@PathVariable Long cartaId) {
        autorizacionService.validarPermiso("CARTA_VER");
        return recetaService.fichaTecnica(cartaId);
    }

    @PutMapping("/carta/{cartaId}")
    public Map<String, Object> guardar(@PathVariable Long cartaId, @RequestBody RecetaService.RecetaSolicitud solicitud) {
        autorizacionService.validarPermiso("CARTA_VER");
        return recetaService.guardar(cartaId, solicitud);
    }

    @DeleteMapping("/carta/{cartaId}")
    public Map<String, String> eliminar(@PathVariable Long cartaId) {
        autorizacionService.validarPermiso("CARTA_VER");
        recetaService.eliminar(cartaId);
        return Map.of("mensaje", "Receta eliminada");
    }

    @GetMapping("/rentabilidad")
    public List<Map<String, Object>> rentabilidad() {
        autorizacionService.validarPermiso("CARTA_VER");
        return recetaService.rentabilidadCarta();
    }
}
