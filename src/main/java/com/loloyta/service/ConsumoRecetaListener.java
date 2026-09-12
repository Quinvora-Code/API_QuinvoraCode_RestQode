package com.loloyta.service;

import com.loloyta.service.eventos.PedidoCobradoEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Se ejecuta solo despues de que el cobro quedo confirmado en la base. Cualquier error
 * aqui se registra y no afecta la venta.
 */
@Component
public class ConsumoRecetaListener {

    private static final Logger log = LoggerFactory.getLogger(ConsumoRecetaListener.class);

    private final ConsumoRecetaService consumoRecetaService;
    private final AvisoInventarioService avisoInventarioService;

    public ConsumoRecetaListener(ConsumoRecetaService consumoRecetaService, AvisoInventarioService avisoInventarioService) {
        this.consumoRecetaService = consumoRecetaService;
        this.avisoInventarioService = avisoInventarioService;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void alCobrarPedido(PedidoCobradoEvent evento) {
        try {
            ConsumoRecetaService.Resultado resultado = consumoRecetaService.descontarInsumos(evento.pedidoId());
            if (!resultado.faltantes().isEmpty()) {
                avisoInventarioService.stockInsuficienteParaReceta(evento.pedidoId(), resultado.faltantes());
            }
            log.info("Pedido {}: {} ({} insumos)", evento.pedidoId(), resultado.motivo(), resultado.productosDescontados());
        } catch (Exception e) {
            log.error("No se pudieron descontar los insumos del pedido {}", evento.pedidoId(), e);
            avisoInventarioService.errorDescuentoReceta(evento.pedidoId(), e.getMessage());
        }
    }
}
