package com.loloyta.controller;

import com.loloyta.model.Cocina;
import com.loloyta.model.EstadoCocina;
import com.loloyta.service.CocinaService;
import com.loloyta.service.AutorizacionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import java.util.Map;

import java.util.List;

@Controller
public class CocinaController {

    @Autowired
    private CocinaService cocinaService;

    @Autowired
    private AutorizacionService autorizacionService;

    @Autowired
    private SimpMessagingTemplate template;

    @GetMapping("/cocina")
    public String mostrarCocina(Model model) {
        autorizacionService.validarPermiso("COCINA_VER");
        List<Cocina> pedidos = cocinaService.listarCocina();
        model.addAttribute("cocina", pedidos);
        return "cocina";
    }

    @GetMapping("/mesa/{num}/pedidos")
    @ResponseBody
    public List<Cocina> listarPorMesa(@PathVariable("num") int num) {
        return cocinaService.listarPorMesa(num);
    }

    /**
     * Cambia el estado de un pedido. Acepta {"estado":"PREPARANDO"} y, por compatibilidad
     * con el formato anterior, también {"activo":true|false}.
     */
    @PutMapping("/cocina/{id}")
    @ResponseBody
    public Cocina actualizar(@PathVariable int id, @RequestBody Map<String, Object> payload) {
        Cocina updatedCocina = cocinaService.cambiarEstado(id, estadoDesdePayload(payload));
        if (updatedCocina != null) {
            template.convertAndSend("/topic/estadoCambiado", updatedCocina);
        }
        return updatedCocina;
    }

    private EstadoCocina estadoDesdePayload(Map<String, Object> payload) {
        Object estado = payload.get("estado");
        if (estado != null) {
            return EstadoCocina.valueOf(estado.toString().toUpperCase());
        }
        // Compatibilidad con el formato anterior basado en el flag "activo"
        return Boolean.TRUE.equals(payload.get("activo")) ? EstadoCocina.RECIBIDO : EstadoCocina.LISTO;
    }

    @PostMapping("/mesa/vaciarPedidos")
    @ResponseBody
    public String vaciarPedidosDeMesa(@RequestBody int numeroMesa) {
        cocinaService.eliminarPedidosPorMesa(numeroMesa);
        return "Mesa " + numeroMesa + " vaciada correctamente";
    }

    @GetMapping("/api/cocina/paginados")
    @ResponseBody
    public Page<Cocina> listarPaginado(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "8") int size,
            @RequestParam(required = false) EstadoCocina estado,
            @RequestParam(required = false) Integer mesa,
            @RequestParam(defaultValue = "false") boolean urgentes) {

        return cocinaService.listarKds(estado, mesa, urgentes, page, size);
    }

    /** Contador de pedidos urgentes, para el badge del filtro. */
    @GetMapping("/api/cocina/urgentes/count")
    @ResponseBody
    public Map<String, Long> contarUrgentes() {
        return Map.of("total", cocinaService.contarUrgentes());
    }

    @PostMapping("/api/cocina/estado-masivo")
    @ResponseBody
    public ResponseEntity<?> actualizarMasivo(@RequestBody Map<String, Object> payload) {
        @SuppressWarnings("unchecked")
        List<Integer> ids = (List<Integer>) payload.get("ids");

        List<Cocina> actualizados = cocinaService.cambiarEstadoMasivo(ids, estadoDesdePayload(payload));
        actualizados.forEach(pedido -> template.convertAndSend("/topic/estadoCambiado", pedido));

        return ResponseEntity.ok(Map.of("mensaje", "Actualizados correctamente"));
    }


}
