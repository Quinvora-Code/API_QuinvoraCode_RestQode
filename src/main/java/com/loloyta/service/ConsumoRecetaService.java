package com.loloyta.service;

import com.loloyta.config.auditoria.UsuarioActual;
import com.loloyta.model.*;
import com.loloyta.model.enums.TipoMovimiento;
import com.loloyta.repository.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Descuenta del almacen los insumos de las recetas de una cuenta cobrada.
 *
 * La dependencia va en un solo sentido: el restaurante usa los servicios del almacen,
 * pero el almacen no conoce pedidos ni recetas (el movimiento guarda solo una referencia
 * generica). Si la funcion esta desactivada o falta stock, la venta no se ve afectada.
 */
@Service
public class ConsumoRecetaService {

    public static final String REFERENCIA_PEDIDO = "PEDIDO";

    public record Faltante(Long productoId, String productoNombre, BigDecimal requerido, BigDecimal disponible) { }

    public record Resultado(boolean ejecutado, String motivo, int productosDescontados, List<Faltante> faltantes) { }

    private static final Logger log = LoggerFactory.getLogger(ConsumoRecetaService.class);

    private final ConfiguracionService configuracionService;
    private final PedidoDetalleRepository detalleRepository;
    private final RecetaService recetaService;
    private final ProductoRepository productoRepository;
    private final StockRepository stockRepository;
    private final StockService stockService;
    private final StockLoteService stockLoteService;
    private final MovimientoRepository movimientoRepository;
    private final AlmacenesRepository almacenesRepository;
    private final UsuarioRepository usuarioRepository;

    public ConsumoRecetaService(ConfiguracionService configuracionService, PedidoDetalleRepository detalleRepository,
                                RecetaService recetaService, ProductoRepository productoRepository,
                                StockRepository stockRepository, StockService stockService,
                                StockLoteService stockLoteService, MovimientoRepository movimientoRepository,
                                AlmacenesRepository almacenesRepository, UsuarioRepository usuarioRepository) {
        this.configuracionService = configuracionService;
        this.detalleRepository = detalleRepository;
        this.recetaService = recetaService;
        this.productoRepository = productoRepository;
        this.stockRepository = stockRepository;
        this.stockService = stockService;
        this.stockLoteService = stockLoteService;
        this.movimientoRepository = movimientoRepository;
        this.almacenesRepository = almacenesRepository;
        this.usuarioRepository = usuarioRepository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Resultado descontarInsumos(Long pedidoId) {
        if (!configuracionService.booleano(ConfiguracionService.DESCONTAR_POR_RECETA, false)) {
            return new Resultado(false, "Descuento por receta desactivado", 0, List.of());
        }
        Optional<Long> almacenId = configuracionService.id(ConfiguracionService.ALMACEN_RESTAURANTE);
        if (almacenId.isEmpty()) {
            return new Resultado(false, "No hay un almacen asignado al restaurante en Configuracion", 0, List.of());
        }
        if (movimientoRepository.existsByReferenciaTipoAndReferenciaId(REFERENCIA_PEDIDO, pedidoId)) {
            return new Resultado(false, "Los insumos de esta cuenta ya fueron descontados", 0, List.of());
        }
        Almacenes almacen = almacenesRepository.findById(almacenId.get()).orElse(null);
        if (almacen == null) {
            return new Resultado(false, "El almacen configurado no existe", 0, List.of());
        }

        // 1) Total por producto de todos los platillos de la cuenta
        Map<Long, BigDecimal> requerido = new LinkedHashMap<>();
        for (PedidoDetalle platillo : detalleRepository.findByPedidoIdAndAnuladoFalseOrderByIdAsc(pedidoId)) {
            if (platillo.getCartaId() == null) continue;
            Optional<Receta> receta = recetaService.recetaActiva(platillo.getCartaId());
            if (receta.isEmpty()) continue;

            for (RecetaDetalle ingrediente : recetaService.ingredientes(receta.get().getId())) {
                Producto producto = productoRepository.findById(ingrediente.getProductoId()).orElse(null);
                if (producto == null) continue;
                try {
                    BigDecimal porPorcion = recetaService.cantidadPorPorcion(ingrediente, producto, receta.get().getRendimiento());
                    requerido.merge(producto.getId(), porPorcion.multiply(platillo.getCantidad()), BigDecimal::add);
                } catch (IllegalStateException e) {
                    log.warn("Receta del item {}: {}", platillo.getCartaId(), e.getMessage());
                }
            }
        }

        // 2) Descontar lo que alcance; lo que no, se informa como faltante
        List<Faltante> faltantes = new ArrayList<>();
        int descontados = 0;
        Usuario usuario = UsuarioActual.id().flatMap(usuarioRepository::findById).orElse(null);

        for (Map.Entry<Long, BigDecimal> entrada : requerido.entrySet()) {
            BigDecimal cantidad = entrada.getValue().setScale(3, RoundingMode.HALF_UP);
            if (cantidad.signum() <= 0) continue;

            Producto producto = productoRepository.findById(entrada.getKey()).orElseThrow();
            Stock stock = stockRepository.findByAlmacenesIdAndProductoId(almacen.getId(), producto.getId()).orElse(null);
            BigDecimal enStock = stock == null || stock.getCantidad() == null ? BigDecimal.ZERO : stock.getCantidad();
            BigDecimal enLotes = stockLoteService.disponibleEnLotes(producto.getId(), almacen.getId());
            BigDecimal disponible = enStock.min(enLotes);

            if (stock == null || disponible.compareTo(cantidad) < 0) {
                faltantes.add(new Faltante(producto.getId(), producto.getNombre(), cantidad, disponible));
                continue;
            }

            stockService.disminuirStock(producto.getId(), almacen.getId(), cantidad);
            stockLoteService.descontarFIFO(producto.getId(), almacen.getId(), cantidad, TipoMovimiento.CONSUMO, pedidoId);

            Movimiento movimiento = new Movimiento();
            movimiento.setTipo(TipoMovimiento.CONSUMO);
            movimiento.setReferenciaTipo(REFERENCIA_PEDIDO);
            movimiento.setReferenciaId(pedidoId);
            movimiento.setAlmacen(almacen);
            movimiento.setProducto(producto);
            movimiento.setCantidad(cantidad);
            movimiento.setFecha(LocalDateTime.now());
            movimiento.setUsuario(usuario);
            movimientoRepository.save(movimiento);
            descontados++;
        }

        return new Resultado(true, faltantes.isEmpty() ? "Insumos descontados" : "Descuento parcial: stock insuficiente",
                descontados, faltantes);
    }
}
