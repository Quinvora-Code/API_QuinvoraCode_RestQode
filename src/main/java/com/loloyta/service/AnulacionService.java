package com.loloyta.service;

import com.loloyta.model.*;
import com.loloyta.model.enums.EstadoDocumento;
import com.loloyta.model.enums.TipoDocumentoAnulable;
import com.loloyta.model.enums.OrigenPrecio;
import com.loloyta.model.enums.TipoMovimiento;
import com.loloyta.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Anula documentos confirmados devolviendo el stock.
 *
 * Nada se borra ni se edita. El documento queda en estado ANULADA, sus
 * movimientos se marcan como anulados para que los reportes dejen de sumarlos,
 * y se crea un movimiento de AJUSTE por cada producto con lo que se devolvio.
 * En el historial quedan los dos hechos: el error y la correccion.
 */
@Service
public class AnulacionService {

    /** Parametro que decide hasta cuando un documento sigue siendo anulable. */
    public static final String HORAS_LIMITE = "anulacion.horas_limite";

    private final AnulacionRepository anulacionRepository;
    private final OrdenCompraRepository ordenCompraRepository;
    private final SalidaRepository salidaRepository;
    private final MermaRepository mermaRepository;
    private final DetalleOrdenCompraRepository detalleOrdenRepository;
    private final DetalleSalidaRepository detalleSalidaRepository;
    private final DetalleMermaRepository detalleMermaRepository;
    private final ConsumoLoteRepository consumoLoteRepository;
    private final StockLoteRepository stockLoteRepository;
    private final StockRepository stockRepository;
    private final MovimientoRepository movimientoRepository;
    private final DetalleMovimientoRepository detalleMovimientoRepository;
    private final ProductoRepository productoRepository;
    private final ProductoPrecioHistorialRepository precioHistorialRepository;
    private final ConfiguracionService configuracionService;
    private final AuthService authService;

    public AnulacionService(AnulacionRepository anulacionRepository,
                            OrdenCompraRepository ordenCompraRepository,
                            SalidaRepository salidaRepository,
                            MermaRepository mermaRepository,
                            DetalleOrdenCompraRepository detalleOrdenRepository,
                            DetalleSalidaRepository detalleSalidaRepository,
                            DetalleMermaRepository detalleMermaRepository,
                            ConsumoLoteRepository consumoLoteRepository,
                            StockLoteRepository stockLoteRepository,
                            StockRepository stockRepository,
                            MovimientoRepository movimientoRepository,
                            DetalleMovimientoRepository detalleMovimientoRepository,
                            ProductoRepository productoRepository,
                            ProductoPrecioHistorialRepository precioHistorialRepository,
                            ConfiguracionService configuracionService,
                            AuthService authService) {
        this.anulacionRepository = anulacionRepository;
        this.ordenCompraRepository = ordenCompraRepository;
        this.salidaRepository = salidaRepository;
        this.mermaRepository = mermaRepository;
        this.detalleOrdenRepository = detalleOrdenRepository;
        this.detalleSalidaRepository = detalleSalidaRepository;
        this.detalleMermaRepository = detalleMermaRepository;
        this.consumoLoteRepository = consumoLoteRepository;
        this.stockLoteRepository = stockLoteRepository;
        this.stockRepository = stockRepository;
        this.movimientoRepository = movimientoRepository;
        this.detalleMovimientoRepository = detalleMovimientoRepository;
        this.productoRepository = productoRepository;
        this.precioHistorialRepository = precioHistorialRepository;
        this.configuracionService = configuracionService;
        this.authService = authService;
    }

    // ---------------- consulta ----------------

    /** Documentos confirmados que todavia se pueden anular, del mas reciente al mas viejo. */
    @Transactional(readOnly = true)
    public List<Map<String, Object>> anulables(String tipoFiltro, Long almacenId) {
        LocalDateTime limite = LocalDateTime.now().minusHours(horasLimite());
        List<Map<String, Object>> filas = new ArrayList<>();

        if (aplica(tipoFiltro, TipoDocumentoAnulable.ORDEN_COMPRA)) {
            for (OrdenCompra o : ordenCompraRepository.findAll()) {
                if (!confirmado(o.getEstado()) || !dentroDelPlazo(o.getFecha(), limite)) continue;
                if (almacenId != null && (o.getAlmacenes() == null || !almacenId.equals(o.getAlmacenes().getId()))) continue;
                List<DetalleOrdenCompra> lineas = detalleOrdenRepository.findByOrdenCompraId(o.getId());
                filas.add(fila(TipoDocumentoAnulable.ORDEN_COMPRA, o.getId(), o.getFecha(),
                        o.getAlmacenes() == null ? null : o.getAlmacenes().getNombre(),
                        o.getProveedor() == null ? null : o.getProveedor().getNombre(),
                        lineas.size(),
                        posteriores(o.getAlmacenes(), o.getFecha(),
                                lineas.stream().map(l -> l.getProducto() == null ? null : l.getProducto().getId()).toList())));
            }
        }

        if (aplica(tipoFiltro, TipoDocumentoAnulable.SALIDA)) {
            for (Salida s : salidaRepository.findAll()) {
                if (!confirmado(s.getEstado()) || !dentroDelPlazo(s.getFecha(), limite)) continue;
                if (almacenId != null && (s.getAlmacenes() == null || !almacenId.equals(s.getAlmacenes().getId()))) continue;
                String destino = s.getAlmacenDestino() != null ? "Almacén " + s.getAlmacenDestino().getNombre()
                        : s.getLocales() != null ? s.getLocales().getNombre() : null;
                List<DetalleSalida> lineas = detalleSalidaRepository.findBySalidaId(s.getId());
                filas.add(fila(TipoDocumentoAnulable.SALIDA, s.getId(), s.getFecha(),
                        s.getAlmacenes() == null ? null : s.getAlmacenes().getNombre(),
                        destino, lineas.size(),
                        posteriores(s.getAlmacenes(), s.getFecha(),
                                lineas.stream().map(l -> l.getProducto() == null ? null : l.getProducto().getId()).toList())));
            }
        }

        if (aplica(tipoFiltro, TipoDocumentoAnulable.MERMA)) {
            for (Merma m : mermaRepository.findAll()) {
                if (!confirmado(m.getEstado()) || !dentroDelPlazo(m.getFecha(), limite)) continue;
                if (almacenId != null && (m.getAlmacen() == null || !almacenId.equals(m.getAlmacen().getId()))) continue;
                List<DetalleMerma> lineas = detalleMermaRepository.findByMermaId(m.getId());
                filas.add(fila(TipoDocumentoAnulable.MERMA, m.getId(), m.getFecha(),
                        m.getAlmacen() == null ? null : m.getAlmacen().getNombre(),
                        m.getMotivo() == null ? null : m.getMotivo().getNombre(),
                        lineas.size(),
                        posteriores(m.getAlmacen(), m.getFecha(),
                                lineas.stream().map(l -> l.getProducto() == null ? null : l.getProducto().getId()).toList())));
            }
        }

        filas.sort((a, b) -> ((LocalDateTime) b.get("fecha")).compareTo((LocalDateTime) a.get("fecha")));
        return filas;
    }

    /** Lo ya anulado, para que quede a la vista quien corrigio que. */
    @Transactional(readOnly = true)
    public List<Map<String, Object>> historial() {
        return anulacionRepository.findAllByOrderByFechaDesc().stream().map(a -> {
            Map<String, Object> fila = new LinkedHashMap<>();
            fila.put("id", a.getId());
            fila.put("documentoTipo", a.getDocumentoTipo().name());
            fila.put("documentoId", a.getDocumentoId());
            fila.put("motivo", a.getMotivo());
            fila.put("fecha", a.getFecha());
            fila.put("usuarioNombre", nombreDe(a.getUsuario()));
            return fila;
        }).toList();
    }

    // ---------------- anulacion ----------------

    @Transactional
    public Map<String, Object> anular(TipoDocumentoAnulable tipo, Long documentoId, String motivo) {
        if (motivo == null || motivo.trim().length() < 5) {
            throw new IllegalStateException("Explica en el motivo por que se anula (al menos 5 caracteres).");
        }
        anulacionRepository.findByDocumentoTipoAndDocumentoId(tipo, documentoId).ifPresent(a -> {
            throw new IllegalStateException("Ese documento ya fue anulado el " + a.getFecha().toLocalDate() + ".");
        });

        int devueltos = switch (tipo) {
            case ORDEN_COMPRA -> anularOrden(documentoId);
            case SALIDA -> anularSalida(documentoId);
            case MERMA -> anularMerma(documentoId);
        };

        Anulacion registro = new Anulacion();
        registro.setDocumentoTipo(tipo);
        registro.setDocumentoId(documentoId);
        registro.setMotivo(motivo.trim());
        registro.setFecha(LocalDateTime.now());
        registro.setUsuario(authService.obtenerUsuarioAutenticado());
        anulacionRepository.save(registro);

        return Map.of("documentoTipo", tipo.name(), "documentoId", documentoId,
                "productosDevueltos", devueltos, "fecha", registro.getFecha());
    }

    /**
     * Una compra se anula sacando del almacen lo que entro. Si de ese lote ya
     * se despacho algo, no se puede: habria que quitar mercaderia que ya salio.
     */
    private int anularOrden(Long ordenId) {
        OrdenCompra orden = ordenCompraRepository.findById(ordenId)
                .orElseThrow(() -> new IllegalStateException("La orden no existe."));
        exigirConfirmadoYEnPlazo(orden.getEstado(), orden.getFecha(), "La orden");

        List<DetalleOrdenCompra> detalles = detalleOrdenRepository.findByOrdenCompraId(ordenId);
        Long almacenId = orden.getAlmacenes() == null ? null : orden.getAlmacenes().getId();

        for (DetalleOrdenCompra d : detalles) {
            StockLote lote = loteDeLaCompra(d, almacenId);
            if (lote != null && lote.getCantidadDisponible().compareTo(d.getCantidad()) < 0) {
                throw new IllegalStateException("No se puede anular: de " + d.getProducto().getNombre()
                        + " ya se despacho parte de lo que ingreso con esta orden.");
            }
        }

        for (DetalleOrdenCompra d : detalles) {
            StockLote lote = loteDeLaCompra(d, almacenId);
            if (lote != null) {
                lote.setCantidadDisponible(lote.getCantidadDisponible().subtract(d.getCantidad()));
                lote.setActivo(lote.getCantidadDisponible().signum() > 0);
                stockLoteRepository.save(lote);
            }
            BigDecimal[] stockAntesDespues = moverStock(almacenId, d.getProducto(), d.getCantidad().negate());
            revertirPrecioSiLoDejoEstaCompra(d.getProducto(), ordenId);
            ajuste(orden.getAlmacenes(), d.getProducto(), d.getCantidad().negate(),
                    d.getPrecioUnitario(), TipoDocumentoAnulable.ORDEN_COMPRA, ordenId, stockAntesDespues);
        }

        marcarMovimientos(movimientoRepository.findByOrdenCompraId(ordenId));
        orden.setEstado(EstadoDocumento.ANULADA);
        ordenCompraRepository.save(orden);
        return detalles.size();
    }

    /** Una salida se anula devolviendo a cada lote exactamente lo que se le saco. */
    private int anularSalida(Long salidaId) {
        Salida salida = salidaRepository.findById(salidaId)
                .orElseThrow(() -> new IllegalStateException("La salida no existe."));
        exigirConfirmadoYEnPlazo(salida.getEstado(), salida.getFecha(), "La salida");

        boolean esTraspaso = salida.getAlmacenDestino() != null;
        Long origenId = salida.getAlmacenes() == null ? null : salida.getAlmacenes().getId();
        Long destinoId = esTraspaso ? salida.getAlmacenDestino().getId() : null;
        List<DetalleSalida> detalles = detalleSalidaRepository.findBySalidaId(salidaId);

        if (esTraspaso) {
            for (DetalleSalida d : detalles) {
                BigDecimal enDestino = stockRepository.findByAlmacenesIdAndProductoId(destinoId, d.getProducto().getId())
                        .map(Stock::getCantidad).orElse(BigDecimal.ZERO);
                if (enDestino.compareTo(d.getCantidadDespacho()) < 0) {
                    throw new IllegalStateException("No se puede anular: en el almacén destino ya no quedan "
                            + d.getCantidadDespacho() + " de " + d.getProducto().getNombre() + ".");
                }
            }
        }

        devolverALotes(TipoMovimiento.SALIDA, salidaId);
        devolverALotes(TipoMovimiento.TRASPASO, salidaId);

        for (DetalleSalida d : detalles) {
            BigDecimal[] stockAntesDespues = moverStock(origenId, d.getProducto(), d.getCantidadDespacho());
            if (esTraspaso) {
                moverStock(destinoId, d.getProducto(), d.getCantidadDespacho().negate());
            }
            ajuste(salida.getAlmacenes(), d.getProducto(), d.getCantidadDespacho(),
                    d.getPrecioUnitario(), TipoDocumentoAnulable.SALIDA, salidaId, stockAntesDespues);
        }

        marcarMovimientos(movimientoRepository.findBySalidaId(salidaId));
        salida.setEstado(EstadoDocumento.ANULADA);
        salidaRepository.save(salida);
        return detalles.size();
    }

    /** Una merma se anula igual que una salida: lo mermado vuelve a su lote. */
    private int anularMerma(Long mermaId) {
        Merma merma = mermaRepository.findById(mermaId)
                .orElseThrow(() -> new IllegalStateException("La merma no existe."));
        exigirConfirmadoYEnPlazo(merma.getEstado(), merma.getFecha(), "La merma");

        Long almacenId = merma.getAlmacen() == null ? null : merma.getAlmacen().getId();
        devolverALotes(TipoMovimiento.MERMA, mermaId);

        List<DetalleMerma> detalles = detalleMermaRepository.findByMermaId(mermaId);
        for (DetalleMerma d : detalles) {
            BigDecimal[] stockAntesDespues = moverStock(almacenId, d.getProducto(), d.getCantidad());
            ajuste(merma.getAlmacen(), d.getProducto(), d.getCantidad(),
                    d.getPrecioUnitario(), TipoDocumentoAnulable.MERMA, mermaId, stockAntesDespues);
        }

        marcarMovimientos(movimientoRepository.findByMermaId(mermaId));
        merma.setEstado(EstadoDocumento.ANULADA);
        mermaRepository.save(merma);
        return detalles.size();
    }

    // ---------------- piezas compartidas ----------------

    /** Devuelve a cada lote lo que ese documento le consumio, segun el registro de consumos. */
    private void devolverALotes(TipoMovimiento tipo, Long referenciaId) {
        for (ConsumoLote consumo : consumoLoteRepository.findByTipoMovimientoAndReferenciaId(tipo, referenciaId)) {
            StockLote lote = consumo.getLote();
            if (lote == null) continue;
            lote.setCantidadDisponible(lote.getCantidadDisponible().add(consumo.getCantidad()));
            lote.setActivo(true);
            stockLoteRepository.save(lote);
        }
    }

    /**
     * El lote que creo esa linea de compra.
     *
     * Desde la V6 la linea lo guarda, que es la unica forma exacta: dos compras
     * del mismo producto al mismo precio crean dos lotes indistinguibles. Para
     * las ordenes anteriores se cae al rodeo de buscarlo por costo.
     */
    private StockLote loteDeLaCompra(DetalleOrdenCompra detalle, Long almacenId) {
        if (detalle.getLote() != null) {
            return detalle.getLote();
        }
        if (almacenId == null || detalle.getProducto() == null) return null;
        return stockLoteRepository.findAll().stream()
                .filter(l -> l.getProducto() != null && l.getProducto().getId().equals(detalle.getProducto().getId()))
                .filter(l -> l.getAlmacen() != null && l.getAlmacen().getId().equals(almacenId))
                .filter(l -> detalle.getPrecioUnitario() == null || l.getCostoUnitario() == null
                        || l.getCostoUnitario().compareTo(detalle.getPrecioUnitario()) == 0)
                .reduce((primero, ultimo) -> ultimo)   // el mas reciente
                .orElse(null);
    }

    /**
     * Si esta compra fue la que dejo el precio actual del producto, se vuelve al
     * anterior. Si despues hubo otra compra mas cara o mas barata, el precio de
     * hoy viene de esa y no se toca.
     */
    private void revertirPrecioSiLoDejoEstaCompra(Producto producto, Long ordenId) {
        if (producto == null) return;

        List<ProductoPrecioHistorial> historial =
                precioHistorialRepository.findByProductoIdOrderByFechaDesc(producto.getId());
        if (historial.isEmpty()) return;

        ProductoPrecioHistorial ultimo = historial.get(0);
        boolean loDejoEstaCompra = ultimo.getOrigen() == OrigenPrecio.ORDEN_COMPRA
                && ordenId.equals(ultimo.getReferenciaId());

        if (loDejoEstaCompra && ultimo.getPrecioAnterior() != null) {
            producto.setPrecioActual(ultimo.getPrecioAnterior());
            productoRepository.save(producto);
        }
    }

    /** Devuelve [stock antes, stock despues] para dejar constancia del cambio. */
    private BigDecimal[] moverStock(Long almacenId, Producto producto, BigDecimal delta) {
        if (almacenId == null || producto == null) return null;
        Stock stock = stockRepository.findByAlmacenesIdAndProductoId(almacenId, producto.getId())
                .orElseThrow(() -> new IllegalStateException(
                        "No existe stock de " + producto.getNombre() + " en ese almacén."));

        BigDecimal actual = stock.getCantidad() == null ? BigDecimal.ZERO : stock.getCantidad();
        BigDecimal nuevo = actual.add(delta);
        if (nuevo.signum() < 0) {
            throw new IllegalStateException("No se puede anular: el stock de " + producto.getNombre()
                    + " quedaria en negativo.");
        }
        stock.setCantidad(nuevo);
        stock.setUltimaActualizacion(LocalDateTime.now());
        stockRepository.save(stock);
        return new BigDecimal[]{actual, nuevo};
    }

    /**
     * El movimiento que deja constancia de lo devuelto, valorizado con lo que
     * de verdad costo esa mercaderia y no con el precio de lista de hoy.
     */
    private void ajuste(Almacenes almacen, Producto producto, BigDecimal cantidad,
                        BigDecimal costoUnitario, TipoDocumentoAnulable tipo, Long documentoId,
                        BigDecimal[] stockAntesDespues) {
        Movimiento mov = new Movimiento();
        mov.setTipo(TipoMovimiento.AJUSTE);
        mov.setAlmacen(almacen);
        mov.setProducto(producto);
        mov.setCantidad(cantidad);
        mov.setFecha(LocalDateTime.now());
        mov.setUsuario(authService.obtenerUsuarioAutenticado());
        mov.setReferenciaTipo("ANULACION_" + tipo.name());
        mov.setReferenciaId(documentoId);
        mov.setPrecioUnitario(costoUnitario);
        movimientoRepository.save(mov);

        // La linea guarda como quedo el almacen, igual que en un traspaso
        DetalleMovimiento linea = new DetalleMovimiento();
        linea.setMovimiento(mov);
        linea.setProducto(producto);
        linea.setCantidad(cantidad.abs());
        if (stockAntesDespues != null) {
            linea.setStockAntesOrigen(stockAntesDespues[0]);
            linea.setStockDespuesOrigen(stockAntesDespues[1]);
        }
        detalleMovimientoRepository.save(linea);
    }

    private void marcarMovimientos(List<Movimiento> movimientos) {
        for (Movimiento m : movimientos) {
            m.setAnulado(true);
            movimientoRepository.save(m);
        }
    }

    private void exigirConfirmadoYEnPlazo(EstadoDocumento estado, LocalDateTime fecha, String etiqueta) {
        if (estado == EstadoDocumento.ANULADA) {
            throw new IllegalStateException(etiqueta + " ya estaba anulada.");
        }
        if (estado != EstadoDocumento.CONFIRMADA) {
            throw new IllegalStateException(etiqueta + " no esta confirmada: se edita o elimina desde su pantalla.");
        }
        if (!dentroDelPlazo(fecha, LocalDateTime.now().minusHours(horasLimite()))) {
            throw new IllegalStateException("Pasaron mas de " + horasLimite()
                    + " horas: corrige con un ajuste de inventario en vez de anular.");
        }
    }

    private int horasLimite() {
        return configuracionService.entero(HORAS_LIMITE, 48);
    }

    private boolean dentroDelPlazo(LocalDateTime fecha, LocalDateTime limite) {
        return fecha != null && fecha.isAfter(limite);
    }

    private boolean confirmado(EstadoDocumento estado) {
        return estado == EstadoDocumento.CONFIRMADA;
    }

    private boolean aplica(String filtro, TipoDocumentoAnulable tipo) {
        return filtro == null || filtro.isBlank() || filtro.equalsIgnoreCase(tipo.name());
    }

    /**
     * Cuantos movimientos hubo despues de este documento sobre los mismos
     * productos. No bloquea nada: con 70 despachos diarios casi todo tendria
     * actividad encima. Es el dato que el supervisor necesita para decidir si
     * esto es una correccion de verdad o ya es un descuadre de inventario.
     */
    private long posteriores(Almacenes almacen, LocalDateTime fecha, List<Long> productoIds) {
        List<Long> ids = productoIds.stream().filter(java.util.Objects::nonNull).toList();
        if (almacen == null || fecha == null || ids.isEmpty()) return 0;
        return movimientoRepository.contarPosteriores(almacen.getId(), fecha, ids);
    }

    private Map<String, Object> fila(TipoDocumentoAnulable tipo, Long id, LocalDateTime fecha,
                                     String almacen, String referencia, int items, long posteriores) {
        Map<String, Object> f = new LinkedHashMap<>();
        f.put("documentoTipo", tipo.name());
        f.put("documentoId", id);
        f.put("fecha", fecha);
        f.put("almacenNombre", almacen);
        f.put("referencia", referencia);
        f.put("items", items);
        f.put("movimientosPosteriores", posteriores);
        return f;
    }

    private String nombreDe(Usuario u) {
        if (u == null) return null;
        String completo = ((u.getNombre() == null ? "" : u.getNombre()) + " "
                + (u.getApellido() == null ? "" : u.getApellido())).trim();
        return completo.isBlank() ? u.getUsername() : completo;
    }
}
