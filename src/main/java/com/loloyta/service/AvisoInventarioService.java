package com.loloyta.service;

import com.loloyta.model.enums.NivelNotificacion;
import com.loloyta.model.enums.TipoNotificacion;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Avisos de inventario originados en el restaurante: quedan en el log y en la campana.
 *
 * Se invocan desde un listener AFTER_COMMIT. En esa fase la transaccion del cobro ya se
 * confirmo, y cualquier escritura que se una a ella nunca se guardaria; por eso cada aviso
 * abre su propia transaccion (REQUIRES_NEW).
 */
@Service
public class AvisoInventarioService {

    private static final Logger log = LoggerFactory.getLogger(AvisoInventarioService.class);

    private final NotificacionService notificacionService;

    public AvisoInventarioService(NotificacionService notificacionService) {
        this.notificacionService = notificacionService;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void stockInsuficienteParaReceta(Long pedidoId, List<ConsumoRecetaService.Faltante> faltantes) {
        String detalle = faltantes.stream()
                .map(f -> f.productoNombre() + " (requiere " + f.requerido().stripTrailingZeros().toPlainString()
                        + ", hay " + f.disponible().stripTrailingZeros().toPlainString() + ")")
                .collect(Collectors.joining(", "));
        log.warn("Pedido {}: stock insuficiente para recetas -> {}", pedidoId, detalle);
        notificacionService.avisar(TipoNotificacion.STOCK_RECETA_INSUFICIENTE, NivelNotificacion.ADVERTENCIA,
                "Insumos sin descontar en la cuenta #" + pedidoId,
                "No alcanzó el stock para: " + detalle + ". Registra el ingreso o ajusta el inventario.",
                "STOCK_VER", "PEDIDO", pedidoId);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void errorDescuentoReceta(Long pedidoId, String detalle) {
        log.error("Pedido {}: error al descontar insumos: {}", pedidoId, detalle);
        notificacionService.avisar(TipoNotificacion.SISTEMA, NivelNotificacion.CRITICO,
                "Error al descontar insumos de la cuenta #" + pedidoId,
                detalle == null ? "Error inesperado" : detalle, "STOCK_VER", "PEDIDO", pedidoId);
    }
}
