package com.loloyta.controller;

import com.loloyta.model.EstadoCocina;
import com.loloyta.service.AutorizacionService;
import com.loloyta.service.PedidoService;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** Panel de cocina (KDS): lee las comandas de las cuentas abiertas. */
@Controller
public class CocinaController {

    private final PedidoService pedidoService;
    private final AutorizacionService autorizacionService;
    private final SimpMessagingTemplate template;

    public CocinaController(PedidoService pedidoService, AutorizacionService autorizacionService, SimpMessagingTemplate template) {
        this.pedidoService = pedidoService;
        this.autorizacionService = autorizacionService;
        this.template = template;
    }

    @GetMapping("/cocina")
    public String mostrarCocina() {
        autorizacionService.validarPermiso("COCINA_VER");
        return "cocina";
    }

    @GetMapping("/api/cocina/paginados")
    @ResponseBody
    public Page<Map<String, Object>> listarPaginado(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "8") int size,
            @RequestParam(required = false) EstadoCocina estado,
            @RequestParam(required = false) Integer mesa,
            @RequestParam(defaultValue = "false") boolean urgentes) {
        return pedidoService.listarCocina(estado, mesa, urgentes, page, size);
    }

    @GetMapping("/api/cocina/urgentes/count")
    @ResponseBody
    public Map<String, Long> contarUrgentes() {
        return Map.of("total", pedidoService.contarUrgentes());
    }

    @PutMapping("/cocina/{id}")
    @ResponseBody
    public Map<String, Object> actualizar(@PathVariable Long id, @RequestBody Map<String, Object> payload) {
        List<Map<String, Object>> actualizados = pedidoService.cambiarEstadoCocina(List.of(id), estadoDe(payload));
        actualizados.forEach(c -> template.convertAndSend("/topic/estadoCambiado", (Object) c));
        return actualizados.isEmpty() ? Map.of() : actualizados.get(0);
    }

    @PostMapping("/api/cocina/estado-masivo")
    @ResponseBody
    public ResponseEntity<?> actualizarMasivo(@RequestBody Map<String, Object> payload) {
        @SuppressWarnings("unchecked")
        List<Number> ids = (List<Number>) payload.get("ids");
        List<Long> idsLong = ids == null ? List.of() : ids.stream().map(Number::longValue).toList();

        pedidoService.cambiarEstadoCocina(idsLong, estadoDe(payload))
                .forEach(c -> template.convertAndSend("/topic/estadoCambiado", (Object) c));
        return ResponseEntity.ok(Map.of("mensaje", "Actualizados correctamente"));
    }

    private EstadoCocina estadoDe(Map<String, Object> payload) {
        Object estado = payload.get("estado");
        if (estado == null) {
            throw new IllegalStateException("Indica el estado.");
        }
        return EstadoCocina.valueOf(estado.toString().toUpperCase());
    }
}
