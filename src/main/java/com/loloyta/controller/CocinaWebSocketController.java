package com.loloyta.controller;

import com.loloyta.model.Cocina;
import com.loloyta.service.CocinaService; // Asegúrate de crear este servicio y sus métodos
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.SendTo;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;

import java.util.Objects;

@Controller
public class CocinaWebSocketController {

    @Autowired
    private CocinaService cocinaService;
    
    @Autowired
    private SimpMessagingTemplate template;

    @MessageMapping("/enviarPedido")
    @SendTo("/topic/recibirPedido")
    public Cocina recibirYGuardar(Cocina cocina) {
        return cocinaService.guardarPedido(cocina);
    }

    @MessageMapping("/eliminarPedido")
    public void eliminarPedidoWebSocket(String idRaw) {
        int id = Integer.parseInt(idRaw);
        cocinaService.eliminarPedido(id);
        template.convertAndSend("/topic/pedidoEliminado", id);
    }

    @MessageMapping("/actualizarPedido")
    public void actualizarPedidoWebSocket(Cocina cocina) {
        Cocina existingCocina = cocinaService.obtenerPedidoPorId(cocina.getId());
        if (existingCocina != null) {
            // Si el mozo cambia el platillo por otro, el comensal vuelve a esperar desde cero
            boolean cambioDePlatillo = !Objects.equals(existingCocina.getNombre(), cocina.getNombre());

            existingCocina.setNombre(cocina.getNombre());
            existingCocina.setDetalle(cocina.getDetalle());
            if (cambioDePlatillo) {
                existingCocina.reiniciarContador();
            }

            Cocina updatedCocina = cocinaService.guardarPedido(existingCocina);
            template.convertAndSend("/topic/recibirPedido", updatedCocina);
        }
    }
}