package com.loloyta.service.impl;

import com.loloyta.model.Almacenes;
import com.loloyta.model.ConsumoLote;
import com.loloyta.model.Producto;
import com.loloyta.model.StockLote;
import com.loloyta.model.enums.TipoMovimiento;
import com.loloyta.repository.AlmacenesRepository;
import com.loloyta.repository.ConsumoLoteRepository;
import com.loloyta.repository.ProductoRepository;
import com.loloyta.repository.StockLoteRepository;
import com.loloyta.service.StockLoteService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
public class StockLoteServiceImpl implements StockLoteService {

    private static final DateTimeFormatter FORMATO_LOTE = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final StockLoteRepository stockLoteRepository;
    private final ProductoRepository productoRepository;
    private final AlmacenesRepository almacenesRepository;
    private final ConsumoLoteRepository consumoLoteRepository;

    public StockLoteServiceImpl(
            StockLoteRepository stockLoteRepository,
            ProductoRepository productoRepository,
            AlmacenesRepository almacenesRepository,
            ConsumoLoteRepository consumoLoteRepository
    ) {
        this.stockLoteRepository = stockLoteRepository;
        this.productoRepository = productoRepository;
        this.almacenesRepository = almacenesRepository;
        this.consumoLoteRepository = consumoLoteRepository;
    }

    @Override
    @Transactional
    public StockLote crearLote(Long productoId, Long almacenId, BigDecimal cantidad, BigDecimal costoUnitario) {
        Producto producto = productoRepository.findById(productoId).orElseThrow();
        Almacenes almacen = almacenesRepository.findById(almacenId).orElseThrow();

        LocalDateTime ahora = LocalDateTime.now();

        StockLote lote = new StockLote();
        lote.setProducto(producto);
        lote.setAlmacen(almacen);
        lote.setCantidadInicial(cantidad);
        lote.setCantidadDisponible(cantidad);
        lote.setCostoUnitario(costoUnitario);
        lote.setFechaIngreso(ahora);
        // Codigo visual facil de leer. Ej.: LT-P5-20260515
        lote.setCodigoLote("LT-P" + producto.getId() + "-" + FORMATO_LOTE.format(ahora));
        lote.setActivo(true);

        return stockLoteRepository.save(lote);
    }

    @Override
    @Transactional
    public void descontarFIFO(Long productoId, Long almacenId, BigDecimal cantidad, TipoMovimiento tipoMovimiento, Long referenciaId) {
        List<StockLote> lotes = stockLoteRepository
                .findByProductoIdAndAlmacenIdAndCantidadDisponibleGreaterThanOrderByFechaIngresoAsc(
                        productoId, almacenId, BigDecimal.ZERO);

        BigDecimal restante = cantidad;

        for (StockLote lote : lotes) {
            if (restante.signum() <= 0) break;

            BigDecimal disponible = lote.getCantidadDisponible();
            BigDecimal consumida;

            if (disponible.compareTo(restante) <= 0) {
                consumida = disponible;
                restante = restante.subtract(disponible);
                lote.setCantidadDisponible(BigDecimal.ZERO);
                lote.setActivo(false);
            } else {
                consumida = restante;
                lote.setCantidadDisponible(disponible.subtract(restante));
                restante = BigDecimal.ZERO;
            }

            stockLoteRepository.save(lote);
            registrarConsumo(lote, consumida, tipoMovimiento, referenciaId);
        }

        if (restante.signum() > 0) {
            throw new RuntimeException("Stock insuficiente por lotes");
        }
    }

    @Override
    @Transactional
    public void consumirLoteEspecifico(Long loteId, BigDecimal cantidad, TipoMovimiento tipoMovimiento, Long referenciaId) {
        StockLote lote = stockLoteRepository.findById(loteId)
                .orElseThrow(() -> new RuntimeException("Lote no encontrado"));

        if (lote.getCantidadDisponible().compareTo(cantidad) < 0) {
            throw new RuntimeException("Stock insuficiente en el lote especificado. Disponible: " + lote.getCantidadDisponible());
        }

        lote.setCantidadDisponible(lote.getCantidadDisponible().subtract(cantidad));
        if (lote.getCantidadDisponible().signum() == 0) {
            lote.setActivo(false);
        }

        stockLoteRepository.save(lote);
        registrarConsumo(lote, cantidad, tipoMovimiento, referenciaId);
    }

    @Override
    @Transactional(readOnly = true)
    public BigDecimal disponibleEnLotes(Long productoId, Long almacenId) {
        BigDecimal total = stockLoteRepository.sumarDisponible(productoId, almacenId);
        return total == null ? BigDecimal.ZERO : total;
    }

    private void registrarConsumo(StockLote lote, BigDecimal cantidad, TipoMovimiento tipoMovimiento, Long referenciaId) {
        ConsumoLote consumo = new ConsumoLote();
        consumo.setLote(lote);
        consumo.setProducto(lote.getProducto());
        consumo.setAlmacen(lote.getAlmacen());
        consumo.setTipoMovimiento(tipoMovimiento);
        consumo.setReferenciaId(referenciaId);
        consumo.setCantidad(cantidad);
        consumo.setCostoUnitario(lote.getCostoUnitario());
        consumo.setFecha(LocalDateTime.now());
        consumoLoteRepository.save(consumo);
    }
}
