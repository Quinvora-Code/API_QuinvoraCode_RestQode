package com.loloyta.controller;

import com.loloyta.config.auditoria.UsuarioActual;
import com.loloyta.service.PedidoService;
import org.springframework.messaging.handler.annotation.MessageExceptionHandler;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;

import java.math.BigDecimal;
import java.util.Map;

/**
 * Canal en tiempo real entre la mesa y la cocina. Los mensajes llevan la sesion HTTP del
 * mozo (HttpSessionHandshakeInterceptor), asi cada comanda queda auditada con su autor.
 */
@Controller
public class CocinaWebSocketController {

    private final PedidoService pedidoService;
    private final SimpMessagingTemplate template;

    public CocinaWebSocketController(PedidoService pedidoService, SimpMessagingTemplate template) {
        this.pedidoService = pedidoService;
        this.template = template;
    }

    /** Payload: { mesaId, cartaId, detalle } (nombre y precio solo si no viene cartaId). */
    @MessageMapping("/enviarPedido")
    public void enviarPedido(Map<String, Object> mensaje, SimpMessageHeaderAccessor cabeceras) {
        Map<String, Object> comanda = UsuarioActual.ejecutarComo(usuario(cabeceras), () ->
                pedidoService.agregarItem(
                        aLong(mensaje.get("mesaId")),
                        aLong(mensaje.get("cartaId")),
                        texto(mensaje.get("nombre")),
                        mensaje.get("precio") == null ? null : new BigDecimal(mensaje.get("precio").toString()),
                        texto(mensaje.get("detalle"))));
        template.convertAndSend("/topic/recibirPedido", (Object) comanda);
    }

    /** Payload: { id, nombre, detalle }. Si cambia el platillo, reinicia el contador de espera. */
    @MessageMapping("/actualizarPedido")
    public void actualizarPedido(Map<String, Object> mensaje, SimpMessageHeaderAccessor cabeceras) {
        Map<String, Object> comanda = UsuarioActual.ejecutarComo(usuario(cabeceras), () ->
                pedidoService.actualizarItem(aLong(mensaje.get("id")), texto(mensaje.get("nombre")), texto(mensaje.get("detalle"))));
        template.convertAndSend("/topic/recibirPedido", (Object) comanda);
    }

    /** Payload: id del platillo. Se anula (no se borra) para conservar la trazabilidad. */
    @MessageMapping("/eliminarPedido")
    public void eliminarPedido(String idRaw, SimpMessageHeaderAccessor cabeceras) {
        Long id = Long.valueOf(idRaw.replace("\"", "").trim());
        Map<String, Object> comanda = UsuarioActual.ejecutarComo(usuario(cabeceras), () -> pedidoService.anularItem(id));
        template.convertAndSend("/topic/pedidoEliminado", (Object) comanda);
    }

    /** Cualquier error de negocio se publica para que la mesa lo muestre al mozo. */
    @MessageExceptionHandler
    public void error(Exception e) {
        String mensaje = e.getMessage() != null ? e.getMessage() : "No se pudo procesar el pedido.";
        template.convertAndSend("/topic/erroresPedido", (Object) Map.of("mensaje", mensaje));
    }

    private static Long usuario(SimpMessageHeaderAccessor cabeceras) {
        Map<String, Object> sesion = cabeceras.getSessionAttributes();
        Object valor = sesion == null ? null : sesion.get(UsuarioActual.SESSION_USER_ID);
        return valor == null ? null : Long.valueOf(valor.toString());
    }

    private static Long aLong(Object valor) {
        if (valor == null || valor.toString().isBlank()) return null;
        return Long.valueOf(valor.toString());
    }

    private static String texto(Object valor) {
        return valor == null ? null : valor.toString();
    }
}
