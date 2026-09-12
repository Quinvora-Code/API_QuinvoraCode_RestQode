package com.loloyta.service;

import com.loloyta.model.EstadoCocina;
import com.loloyta.model.PedidoDetalle;
import com.loloyta.model.Stock;
import com.loloyta.model.StockLote;
import com.loloyta.model.enums.NivelNotificacion;
import com.loloyta.model.enums.TipoNotificacion;
import com.loloyta.repository.PedidoDetalleRepository;
import com.loloyta.repository.StockLotePorVencer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Revisa periodicamente las condiciones que merecen una alerta y mantiene sincronizadas
 * las notificaciones: crea las nuevas y resuelve las que ya no aplican.
 */
@Component
public class AlertasProgramadas {

    private static final Logger log = LoggerFactory.getLogger(AlertasProgramadas.class);

    private final NotificacionService notificacionService;
    private final StockService stockService;
    private final StockLotePorVencer lotesPorVencer;
    private final PedidoDetalleRepository detalleRepository;
    private final ConfiguracionService configuracionService;

    public AlertasProgramadas(NotificacionService notificacionService, StockService stockService,
                              StockLotePorVencer lotesPorVencer, PedidoDetalleRepository detalleRepository,
                              ConfiguracionService configuracionService) {
        this.notificacionService = notificacionService;
        this.stockService = stockService;
        this.lotesPorVencer = lotesPorVencer;
        this.detalleRepository = detalleRepository;
        this.configuracionService = configuracionService;
    }

    /** Stock por debajo del minimo y lotes por vencer: cada 5 minutos. */
    @Scheduled(initialDelay = 30_000, fixedDelay = 300_000)
    @Transactional
    public void revisarInventario() {
        try {
            Set<Long> stockVigente = new HashSet<>();
            for (Stock s : stockService.listarStockBajo()) {
                stockVigente.add(s.getId());
                boolean agotado = s.getCantidad() == null || s.getCantidad().signum() <= 0;
                notificacionService.avisar(TipoNotificacion.STOCK_BAJO,
                        agotado ? NivelNotificacion.CRITICO : NivelNotificacion.ADVERTENCIA,
                        (agotado ? "Sin stock: " : "Stock bajo: ") + s.getProducto().getNombre(),
                        s.getAlmacenes().getNombre() + " · quedan " + s.getCantidad().stripTrailingZeros().toPlainString()
                                + " " + s.getProducto().getUnidadMedida() + " (mínimo " + s.getProducto().getStockMinimo().stripTrailingZeros().toPlainString() + ")",
                        "STOCK_VER", "STOCK", s.getId());
            }
            notificacionService.resolverAusentes(TipoNotificacion.STOCK_BAJO, stockVigente);

            int dias = configuracionService.entero(ConfiguracionService.DIAS_ALERTA_VENCIMIENTO, 7);
            Set<Long> lotesVigentes = new HashSet<>();
            for (StockLote lote : lotesPorVencer.buscarPorVencer(LocalDateTime.now().plusDays(dias))) {
                lotesVigentes.add(lote.getLoteId());
                long restantes = ChronoUnit.DAYS.between(LocalDate.now(), lote.getFechaVencimiento().toLocalDate());
                notificacionService.avisar(TipoNotificacion.LOTE_POR_VENCER,
                        restantes <= 0 ? NivelNotificacion.CRITICO : NivelNotificacion.ADVERTENCIA,
                        (restantes <= 0 ? "Lote vencido: " : "Lote por vencer: ") + lote.getProducto().getNombre(),
                        lote.getCodigoLote() + " en " + lote.getAlmacen().getNombre() + " · "
                                + (restantes <= 0 ? "venció" : "vence en " + restantes + " día(s)")
                                + " · saldo " + lote.getCantidadDisponible().stripTrailingZeros().toPlainString(),
                        "STOCK_VER", "LOTE", lote.getLoteId());
            }
            notificacionService.resolverAusentes(TipoNotificacion.LOTE_POR_VENCER, lotesVigentes);
        } catch (Exception e) {
            log.error("Fallo la revision de alertas de inventario", e);
        }
    }

    /** Comandas que superaron el tiempo critico del panel de cocina: cada minuto. */
    @Scheduled(initialDelay = 45_000, fixedDelay = 60_000)
    @Transactional
    public void revisarPedidosUrgentes() {
        try {
            int minutosCritico = configuracionService.entero(ConfiguracionService.KDS_MINUTOS_CRITICO, 30);
            List<PedidoDetalle> urgentes = detalleRepository.buscarUrgentes(LocalDateTime.now().minusMinutes(minutosCritico), EstadoCocina.LISTO);

            Set<Long> vigentes = new HashSet<>();
            for (PedidoDetalle d : urgentes) {
                vigentes.add(d.getId());
                long minutos = Duration.between(d.getFechaEnvio(), LocalDateTime.now()).toMinutes();
                notificacionService.avisar(TipoNotificacion.PEDIDO_URGENTE, NivelNotificacion.CRITICO,
                        "Pedido demorado: " + d.getNombre(),
                        "Mesa " + (d.getPedido().getNumeroMesa() == null ? "-" : d.getPedido().getNumeroMesa())
                                + " espera hace " + minutos + " min (" + d.getEstadoCocina().name().toLowerCase() + ")",
                        "COCINA_VER", "PEDIDO_DETALLE", d.getId());
            }
            notificacionService.resolverAusentes(TipoNotificacion.PEDIDO_URGENTE, vigentes);
        } catch (Exception e) {
            log.error("Fallo la revision de pedidos urgentes", e);
        }
    }
}
