package com.loloyta.service;

import com.loloyta.model.Cliente;
import com.loloyta.model.Comprobante;
import com.loloyta.model.Pedido;
import com.loloyta.model.SerieComprobante;
import com.loloyta.model.enums.EstadoComprobante;
import com.loloyta.model.enums.EstadoSunat;
import com.loloyta.model.enums.TipoComprobante;
import com.loloyta.repository.ComprobanteRepository;
import com.loloyta.repository.SerieComprobanteRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class ComprobanteService {

    private final ComprobanteRepository comprobanteRepository;
    private final SerieComprobanteRepository serieRepository;
    private final ConfiguracionService configuracionService;

    public ComprobanteService(ComprobanteRepository comprobanteRepository, SerieComprobanteRepository serieRepository,
                              ConfiguracionService configuracionService) {
        this.comprobanteRepository = comprobanteRepository;
        this.serieRepository = serieRepository;
        this.configuracionService = configuracionService;
    }

    /**
     * Emite el comprobante de una cuenta. Los precios de la carta incluyen IGV, asi que
     * la base imponible se obtiene dividiendo el total entre (1 + IGV).
     */
    @Transactional
    public Comprobante emitir(Pedido pedido, TipoComprobante tipo, Cliente cliente) {
        List<SerieComprobante> series = serieRepository.bloquearSeriesActivas(pedido.getSedeId(), tipo);
        if (series.isEmpty()) {
            throw new IllegalStateException("No hay una serie activa de " + tipo + " para esta sede. Configurala en Configuracion.");
        }

        SerieComprobante serie = series.get(0);
        int correlativo = serie.getUltimoCorrelativo() + 1;
        serie.setUltimoCorrelativo(correlativo);
        serieRepository.save(serie);

        BigDecimal igvPorcentaje = configuracionService.decimal(ConfiguracionService.IGV_PORCENTAJE, new BigDecimal("18"));
        BigDecimal total = pedido.getTotal().setScale(2, RoundingMode.HALF_UP);
        BigDecimal divisor = BigDecimal.ONE.add(igvPorcentaje.divide(new BigDecimal("100"), 6, RoundingMode.HALF_UP));
        BigDecimal opGravada = total.divide(divisor, 2, RoundingMode.HALF_UP);

        Comprobante comprobante = new Comprobante();
        comprobante.setPedidoId(pedido.getId());
        comprobante.setSerieId(serie.getId());
        comprobante.setTipo(tipo);
        comprobante.setSerie(serie.getSerie());
        comprobante.setCorrelativo(correlativo);
        comprobante.setNumero(serie.getSerie() + "-" + String.format("%08d", correlativo));
        comprobante.setIgvPorcentaje(igvPorcentaje);
        comprobante.setOpGravada(opGravada);
        comprobante.setIgv(total.subtract(opGravada));
        comprobante.setTotal(total);
        comprobante.setEstado(EstadoComprobante.EMITIDO);
        comprobante.setEstadoSunat(tipo == TipoComprobante.TICKET ? EstadoSunat.NO_APLICA : EstadoSunat.PENDIENTE);
        comprobante.setFechaEmision(LocalDateTime.now());

        if (cliente != null) {
            comprobante.setClienteId(cliente.getId());
            comprobante.setClienteTipoDocumento(cliente.getTipoDocumento().name());
            comprobante.setClienteDocumento(cliente.getNumeroDocumento());
            comprobante.setClienteNombre(cliente.getNombre());
            comprobante.setClienteDireccion(cliente.getDireccion());
        }

        return comprobanteRepository.save(comprobante);
    }

    @Transactional
    public Comprobante anular(Long comprobanteId, String motivo) {
        if (motivo == null || motivo.trim().length() < 5) {
            throw new IllegalStateException("Indica el motivo de la anulacion (minimo 5 caracteres).");
        }
        Comprobante comprobante = comprobanteRepository.findById(comprobanteId)
                .orElseThrow(() -> new IllegalStateException("El comprobante no existe."));
        if (comprobante.getEstado() == EstadoComprobante.ANULADO) {
            return comprobante;
        }
        comprobante.setEstado(EstadoComprobante.ANULADO);
        comprobante.setMotivoAnulacion(motivo.trim());
        return comprobanteRepository.save(comprobante);
    }

    public List<Comprobante> porPedido(Long pedidoId) {
        return comprobanteRepository.findByPedidoIdOrderByIdDesc(pedidoId);
    }

    public List<SerieComprobante> series() {
        return serieRepository.findAllByOrderBySedeIdAscTipoAscSerieAsc();
    }

    @Transactional
    public SerieComprobante guardarSerie(Long id, Long sedeId, TipoComprobante tipo, String serie, Boolean activo) {
        String codigo = serie == null ? "" : serie.trim().toUpperCase();
        if (!codigo.matches("[A-Z][A-Z0-9]{3}")) {
            throw new IllegalStateException("La serie debe tener 4 caracteres y empezar con una letra. Ej.: B001");
        }
        if (tipo == null) {
            throw new IllegalStateException("Selecciona el tipo de comprobante.");
        }

        SerieComprobante registro = id == null
                ? new SerieComprobante()
                : serieRepository.findById(id).orElseThrow(() -> new IllegalStateException("La serie no existe."));
        if (id != null && !registro.getSerie().equals(codigo) && registro.getUltimoCorrelativo() > 0) {
            throw new IllegalStateException("No se puede cambiar el codigo de una serie que ya emitio comprobantes.");
        }

        registro.setSedeId(sedeId == null ? configuracionService.sedePrincipalId() : sedeId);
        registro.setTipo(tipo);
        registro.setSerie(codigo);
        registro.setActivo(activo == null || activo);
        return serieRepository.save(registro);
    }
}
