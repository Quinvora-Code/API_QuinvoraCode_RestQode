package com.loloyta.service;

import com.loloyta.dto.SugerenciaCompraDto;
import com.loloyta.model.Almacenes;
import com.loloyta.model.EstadoCocina;
import com.loloyta.model.PedidoDetalle;
import com.loloyta.model.Stock;
import com.loloyta.model.StockLote;
import com.loloyta.model.enums.EstadoDocumento;
import com.loloyta.model.enums.NivelNotificacion;
import com.loloyta.model.enums.TipoNotificacion;
import com.loloyta.repository.AlmacenesRepository;
import com.loloyta.repository.MovimientoRepository;
import com.loloyta.repository.OrdenCompraRepository;
import com.loloyta.repository.PedidoDetalleRepository;
import com.loloyta.repository.StockLotePorVencer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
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
    private final SugerenciaCompraService sugerenciaCompraService;
    private final AlmacenesRepository almacenesRepository;
    private final OrdenCompraRepository ordenCompraRepository;
    private final MovimientoRepository movimientoRepository;

    public AlertasProgramadas(NotificacionService notificacionService, StockService stockService,
                              StockLotePorVencer lotesPorVencer, PedidoDetalleRepository detalleRepository,
                              ConfiguracionService configuracionService,
                              SugerenciaCompraService sugerenciaCompraService,
                              AlmacenesRepository almacenesRepository,
                              OrdenCompraRepository ordenCompraRepository,
                              MovimientoRepository movimientoRepository) {
        this.notificacionService = notificacionService;
        this.stockService = stockService;
        this.lotesPorVencer = lotesPorVencer;
        this.detalleRepository = detalleRepository;
        this.configuracionService = configuracionService;
        this.sugerenciaCompraService = sugerenciaCompraService;
        this.almacenesRepository = almacenesRepository;
        this.ordenCompraRepository = ordenCompraRepository;
        this.movimientoRepository = movimientoRepository;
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
                                + " " + s.getProducto().getUnidadMedida() + " (mínimo "
                                + (s.getStockMinimo() != null ? s.getStockMinimo() : s.getProducto().getStockMinimo())
                                        .stripTrailingZeros().toPlainString() + ")",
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

    /**
     * Compras y movimientos fuera de lo normal: cada 15 minutos.
     * Avisa que hay una compra por sugerir, pero nunca la crea: eso lo decide el usuario.
     */
    @Scheduled(initialDelay = 60_000, fixedDelay = 900_000)
    @Transactional
    public void revisarCompras() {
        try {
            revisarReposicion();
            revisarOrdenesPendientes();
            revisarMovimientosDelDia();
        } catch (Exception e) {
            log.error("Fallo la revision de compras y movimientos", e);
        }
    }

    /** Productos que llegaron a su punto de reposicion, por almacen. */
    private void revisarReposicion() {
        Set<Long> almacenesConFaltantes = new HashSet<>();

        for (Almacenes almacen : almacenesRepository.findAll()) {
            if (Boolean.FALSE.equals(almacen.getActivo())) continue;

            SugerenciaCompraDto sugerencia = sugerenciaCompraService.generar(almacen.getId());
            if (sugerencia.lineas() == 0) continue;

            almacenesConFaltantes.add(almacen.getId());
            notificacionService.avisar(TipoNotificacion.REPOSICION_SUGERIDA, NivelNotificacion.ADVERTENCIA,
                    sugerencia.lineas() + " producto(s) por reponer en " + almacen.getNombre(),
                    "Compra sugerida por S/ " + sugerencia.total() + " a " + sugerencia.grupos().size()
                            + " proveedor(es). Revísala en Ingresos con el botón Sugerir compra.",
                    "ORDENES_VER", "ALMACEN", almacen.getId());
        }
        notificacionService.resolverAusentes(TipoNotificacion.REPOSICION_SUGERIDA, almacenesConFaltantes);
    }

    /** Ordenes de compra que se acumulan sin confirmar. */
    private void revisarOrdenesPendientes() {
        int maximo = configuracionService.entero(ConfiguracionService.ALERTAS_ORDENES_PENDIENTES, 5);
        long pendientes = ordenCompraRepository.countByEstado(EstadoDocumento.PENDIENTE);

        if (pendientes >= maximo) {
            notificacionService.avisar(TipoNotificacion.ORDENES_PENDIENTES, NivelNotificacion.ADVERTENCIA,
                    pendientes + " órdenes de compra sin confirmar",
                    "Se acumulan órdenes en estado pendiente. Confírmalas o anúlalas para que el stock refleje la realidad.",
                    "ORDENES_VER", "ORDENES", 0L);
            notificacionService.resolverAusentes(TipoNotificacion.ORDENES_PENDIENTES, Set.of(0L));
        } else {
            notificacionService.resolverAusentes(TipoNotificacion.ORDENES_PENDIENTES, Set.of());
        }
    }

    /** Gasto y cantidad de salidas del dia comparados con el promedio de los ultimos 30 dias. */
    private void revisarMovimientosDelDia() {
        LocalDateTime inicioHoy = LocalDate.now().atStartOfDay();
        LocalDateTime inicioVentana = inicioHoy.minusDays(30);
        long referenciaDia = LocalDate.now().toEpochDay();
        Set<Long> diaVigente = new HashSet<>();

        BigDecimal gastoHoy = valor(movimientoRepository.gastoSalidasEntre(inicioHoy, inicioHoy.plusDays(1)));
        BigDecimal promedioGasto = valor(movimientoRepository.gastoSalidasEntre(inicioVentana, inicioHoy))
                .divide(BigDecimal.valueOf(30), 2, java.math.RoundingMode.HALF_UP);
        BigDecimal factorGasto = configuracionService.decimal(ConfiguracionService.ALERTAS_GASTO_FACTOR, BigDecimal.valueOf(2));

        if (promedioGasto.signum() > 0 && gastoHoy.compareTo(promedioGasto.multiply(factorGasto)) > 0) {
            diaVigente.add(referenciaDia);
            notificacionService.avisar(TipoNotificacion.GASTO_INUSUAL, NivelNotificacion.ADVERTENCIA,
                    "Gasto del día fuera de lo normal: S/ " + gastoHoy,
                    "Hoy se despachó S/ " + gastoHoy + " y el promedio diario del último mes es S/ " + promedioGasto
                            + ". Revisa las salidas del día.",
                    "MOVIMIENTOS_VER", "DIA", referenciaDia);
        }
        notificacionService.resolverAusentes(TipoNotificacion.GASTO_INUSUAL, diaVigente);

        Set<Long> salidasVigentes = new HashSet<>();
        long salidasHoy = movimientoRepository.contarSalidasEntre(inicioHoy, inicioHoy.plusDays(1));
        double promedioSalidas = movimientoRepository.contarSalidasEntre(inicioVentana, inicioHoy) / 30.0;
        double factorSalidas = configuracionService.decimal(ConfiguracionService.ALERTAS_SALIDAS_FACTOR,
                BigDecimal.valueOf(2)).doubleValue();

        if (promedioSalidas >= 1 && salidasHoy > promedioSalidas * factorSalidas) {
            salidasVigentes.add(referenciaDia);
            notificacionService.avisar(TipoNotificacion.SALIDAS_INUSUALES, NivelNotificacion.INFO,
                    salidasHoy + " salidas registradas hoy",
                    "El promedio diario del último mes es " + Math.round(promedioSalidas)
                            + ". Puede ser un día fuerte o un despacho duplicado.",
                    "SALIDAS_VER", "DIA", referenciaDia);
        }
        notificacionService.resolverAusentes(TipoNotificacion.SALIDAS_INUSUALES, salidasVigentes);
    }

    private BigDecimal valor(BigDecimal valor) {
        return valor == null ? BigDecimal.ZERO : valor;
    }
}
