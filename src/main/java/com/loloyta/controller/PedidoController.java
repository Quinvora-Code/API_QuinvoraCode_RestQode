package com.loloyta.controller;

import com.loloyta.service.AutorizacionService;
import com.loloyta.service.ComprobanteService;
import com.loloyta.service.PedidoService;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/pedidos")
public class PedidoController {

    private final PedidoService pedidoService;
    private final ComprobanteService comprobanteService;
    private final AutorizacionService autorizacionService;
    private final SimpMessagingTemplate template;

    public PedidoController(PedidoService pedidoService, ComprobanteService comprobanteService,
                            AutorizacionService autorizacionService, SimpMessagingTemplate template) {
        this.pedidoService = pedidoService;
        this.comprobanteService = comprobanteService;
        this.autorizacionService = autorizacionService;
        this.template = template;
    }

    @GetMapping("/mesa/{mesaId}")
    public Map<String, Object> cuentaDeMesa(@PathVariable Long mesaId) {
        autorizacionService.validarPermiso("MESAS_VER");
        return pedidoService.cuentaDeMesa(mesaId);
    }

    @GetMapping("/mesas/estado")
    public List<Map<String, Object>> estadoMesas() {
        return pedidoService.estadoMesas();
    }

    @PostMapping("/{id}/cobrar")
    public Map<String, Object> cobrar(@PathVariable Long id, @RequestBody PedidoService.CobroSolicitud solicitud) {
        autorizacionService.validarPermiso("MESAS_VER");
        Map<String, Object> resultado = pedidoService.cobrar(id, solicitud);
        // La cuenta cerrada desaparece del panel de cocina
        template.convertAndSend("/topic/estadoCambiado", (Object) Map.of("pedidoId", id, "cerrado", true));
        return resultado;
    }

    @PostMapping("/{id}/anular")
    public Map<String, Object> anular(@PathVariable Long id, @RequestBody Map<String, String> cuerpo) {
        autorizacionService.validarPermiso("CAJA_VER");
        Map<String, Object> resultado = pedidoService.anularPedido(id, cuerpo.get("motivo"));
        template.convertAndSend("/topic/estadoCambiado", (Object) Map.of("pedidoId", id, "cerrado", true));
        return resultado;
    }

    @GetMapping("/{id}/impresion")
    public Map<String, Object> impresion(@PathVariable Long id) {
        return pedidoService.datosImpresion(id);
    }

    @PostMapping("/comprobantes/{comprobanteId}/anular")
    public Object anularComprobante(@PathVariable Long comprobanteId, @RequestBody Map<String, String> cuerpo) {
        autorizacionService.validarPermiso("CAJA_VER");
        return comprobanteService.anular(comprobanteId, cuerpo.get("motivo"));
    }
}
