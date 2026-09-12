package com.loloyta.service;

import com.loloyta.model.*;
import com.loloyta.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

/** Recetas de la carta y su costeo con el precio vigente de cada insumo. */
@Service
public class RecetaService {

    public record IngredienteSolicitud(Long productoId, Long unidadMedidaId, BigDecimal cantidad, BigDecimal mermaPorcentaje) { }

    public record RecetaSolicitud(BigDecimal rendimiento, String preparacion, Boolean activo, List<IngredienteSolicitud> ingredientes) { }

    private static final BigDecimal CIEN = new BigDecimal("100");

    private final RecetaRepository recetaRepository;
    private final RecetaDetalleRepository detalleRepository;
    private final CartaRepository cartaRepository;
    private final ProductoRepository productoRepository;
    private final UnidadMedidaService unidadMedidaService;

    public RecetaService(RecetaRepository recetaRepository, RecetaDetalleRepository detalleRepository,
                         CartaRepository cartaRepository, ProductoRepository productoRepository,
                         UnidadMedidaService unidadMedidaService) {
        this.recetaRepository = recetaRepository;
        this.detalleRepository = detalleRepository;
        this.cartaRepository = cartaRepository;
        this.productoRepository = productoRepository;
        this.unidadMedidaService = unidadMedidaService;
    }

    public Optional<Receta> recetaActiva(Long cartaId) {
        return recetaRepository.findByCartaId(cartaId).filter(r -> Boolean.TRUE.equals(r.getActivo()));
    }

    public List<RecetaDetalle> ingredientes(Long recetaId) {
        return detalleRepository.findByRecetaIdOrderByIdAsc(recetaId);
    }

    /** Receta de un item con su costo, precio de venta y margen. */
    @Transactional(readOnly = true)
    public Map<String, Object> fichaTecnica(Long cartaId) {
        Carta carta = cartaRepository.findById(cartaId)
                .orElseThrow(() -> new IllegalStateException("El item de la carta no existe."));
        Optional<Receta> receta = recetaRepository.findByCartaId(cartaId);

        List<Map<String, Object>> lineas = new ArrayList<>();
        BigDecimal costoTotal = BigDecimal.ZERO;
        boolean costoCompleto = true;

        if (receta.isPresent()) {
            for (RecetaDetalle detalle : ingredientes(receta.get().getId())) {
                Map<String, Object> linea = lineaCosteada(detalle);
                lineas.add(linea);
                if (linea.get("costo") instanceof BigDecimal costo) {
                    costoTotal = costoTotal.add(costo);
                } else {
                    costoCompleto = false;
                }
            }
        }

        BigDecimal rendimiento = receta.map(Receta::getRendimiento).orElse(BigDecimal.ONE);
        BigDecimal costoPorcion = costoTotal.divide(rendimiento, 4, RoundingMode.HALF_UP);
        BigDecimal precio = carta.getPrecio() == null ? BigDecimal.ZERO : carta.getPrecio();
        BigDecimal margen = precio.subtract(costoPorcion);

        Map<String, Object> ficha = new LinkedHashMap<>();
        ficha.put("cartaId", carta.getId());
        ficha.put("cartaNombre", carta.getNombre());
        ficha.put("precioVenta", precio);
        ficha.put("tieneReceta", receta.isPresent());
        ficha.put("recetaId", receta.map(Receta::getId).orElse(null));
        ficha.put("rendimiento", rendimiento);
        ficha.put("preparacion", receta.map(Receta::getPreparacion).orElse(null));
        ficha.put("activo", receta.map(Receta::getActivo).orElse(true));
        ficha.put("ingredientes", lineas);
        ficha.put("costoTotal", costoTotal.setScale(2, RoundingMode.HALF_UP));
        ficha.put("costoPorcion", costoPorcion.setScale(2, RoundingMode.HALF_UP));
        ficha.put("margen", margen.setScale(2, RoundingMode.HALF_UP));
        ficha.put("margenPorcentaje", precio.signum() == 0 ? BigDecimal.ZERO
                : margen.multiply(CIEN).divide(precio, 1, RoundingMode.HALF_UP));
        ficha.put("costoCompleto", costoCompleto);
        return ficha;
    }

    @Transactional
    public Map<String, Object> guardar(Long cartaId, RecetaSolicitud solicitud) {
        if (!cartaRepository.existsById(cartaId)) {
            throw new IllegalStateException("El item de la carta no existe.");
        }
        BigDecimal rendimiento = solicitud.rendimiento() == null ? BigDecimal.ONE : solicitud.rendimiento();
        if (rendimiento.signum() <= 0) {
            throw new IllegalStateException("El rendimiento debe ser mayor a cero.");
        }
        if (solicitud.ingredientes() == null || solicitud.ingredientes().isEmpty()) {
            throw new IllegalStateException("Agrega al menos un ingrediente.");
        }

        Set<Long> productos = new HashSet<>();
        for (IngredienteSolicitud ingrediente : solicitud.ingredientes()) {
            if (ingrediente.productoId() == null || !productos.add(ingrediente.productoId())) {
                throw new IllegalStateException("Cada ingrediente debe ser un producto distinto.");
            }
            if (ingrediente.cantidad() == null || ingrediente.cantidad().signum() <= 0) {
                throw new IllegalStateException("La cantidad de cada ingrediente debe ser mayor a cero.");
            }
            BigDecimal merma = ingrediente.mermaPorcentaje() == null ? BigDecimal.ZERO : ingrediente.mermaPorcentaje();
            if (merma.signum() < 0 || merma.compareTo(CIEN) >= 0) {
                throw new IllegalStateException("La merma debe estar entre 0 y 99%.");
            }
            Producto producto = productoRepository.findById(ingrediente.productoId())
                    .orElseThrow(() -> new IllegalStateException("Uno de los productos no existe."));
            // Falla ahora, al guardar, si no hay forma de convertir la unidad elegida
            if (producto.getUnidad() != null) {
                unidadMedidaService.convertir(BigDecimal.ONE, ingrediente.unidadMedidaId(), producto.getUnidad().getId(), producto.getId());
            }
        }

        Receta receta = recetaRepository.findByCartaId(cartaId).orElseGet(() -> {
            Receta nueva = new Receta();
            nueva.setCartaId(cartaId);
            return nueva;
        });
        receta.setRendimiento(rendimiento);
        receta.setPreparacion(solicitud.preparacion() == null || solicitud.preparacion().isBlank() ? null : solicitud.preparacion().trim());
        receta.setActivo(solicitud.activo() == null || solicitud.activo());
        receta = recetaRepository.save(receta);

        detalleRepository.deleteByRecetaId(receta.getId());
        detalleRepository.flush();
        for (IngredienteSolicitud ingrediente : solicitud.ingredientes()) {
            RecetaDetalle detalle = new RecetaDetalle();
            detalle.setRecetaId(receta.getId());
            detalle.setProductoId(ingrediente.productoId());
            detalle.setUnidadMedidaId(ingrediente.unidadMedidaId());
            detalle.setCantidad(ingrediente.cantidad());
            detalle.setMermaPorcentaje(ingrediente.mermaPorcentaje() == null ? BigDecimal.ZERO : ingrediente.mermaPorcentaje());
            detalleRepository.save(detalle);
        }
        return fichaTecnica(cartaId);
    }

    @Transactional
    public void eliminar(Long cartaId) {
        recetaRepository.findByCartaId(cartaId).ifPresent(receta -> {
            detalleRepository.deleteByRecetaId(receta.getId());
            recetaRepository.delete(receta);
        });
    }

    /**
     * Cantidad de un insumo que consume UNA porcion, expresada en la unidad del producto
     * e incluyendo la merma de preparacion.
     */
    public BigDecimal cantidadPorPorcion(RecetaDetalle detalle, Producto producto, BigDecimal rendimiento) {
        BigDecimal factorMerma = BigDecimal.ONE.add(detalle.getMermaPorcentaje().divide(CIEN, 6, RoundingMode.HALF_UP));
        BigDecimal bruta = detalle.getCantidad().multiply(factorMerma);
        BigDecimal enUnidadProducto = producto.getUnidad() == null
                ? bruta
                : unidadMedidaService.convertir(bruta, detalle.getUnidadMedidaId(), producto.getUnidad().getId(), producto.getId());
        return enUnidadProducto.divide(rendimiento, 6, RoundingMode.HALF_UP);
    }

    /** Rentabilidad de todos los items de la carta (reporte). */
    @Transactional(readOnly = true)
    public List<Map<String, Object>> rentabilidadCarta() {
        return cartaRepository.findAll().stream()
                .map(c -> fichaTecnica(c.getId()))
                .sorted(Comparator.comparing((Map<String, Object> f) -> (BigDecimal) f.get("margen")).reversed())
                .toList();
    }

    private Map<String, Object> lineaCosteada(RecetaDetalle detalle) {
        Map<String, Object> linea = new LinkedHashMap<>();
        Producto producto = productoRepository.findById(detalle.getProductoId()).orElse(null);
        UnidadMedida unidad = unidadMedidaService.obtener(detalle.getUnidadMedidaId());

        linea.put("productoId", detalle.getProductoId());
        linea.put("productoNombre", producto != null ? producto.getNombre() : "(producto eliminado)");
        linea.put("unidadProducto", producto != null ? producto.getUnidadMedida() : null);
        linea.put("unidadMedidaId", unidad.getId());
        linea.put("unidadCodigo", unidad.getCodigo());
        linea.put("cantidad", detalle.getCantidad());
        linea.put("mermaPorcentaje", detalle.getMermaPorcentaje());
        linea.put("precioUnitarioProducto", producto != null ? producto.getPrecioActual() : null);

        if (producto == null) {
            linea.put("costo", null);
            linea.put("aviso", "El producto ya no existe");
            return linea;
        }
        try {
            BigDecimal cantidadProducto = cantidadPorPorcion(detalle, producto, BigDecimal.ONE);
            linea.put("cantidadEnUnidadProducto", cantidadProducto.setScale(3, RoundingMode.HALF_UP));
            linea.put("costo", cantidadProducto.multiply(producto.getPrecioActual()).setScale(4, RoundingMode.HALF_UP));
        } catch (IllegalStateException e) {
            linea.put("costo", null);
            linea.put("aviso", e.getMessage());
        }
        return linea;
    }
}
