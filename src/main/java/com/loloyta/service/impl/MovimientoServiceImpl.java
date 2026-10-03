package com.loloyta.service.impl;

import com.loloyta.model.enums.TipoMovimiento;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

import com.loloyta.dto.MovimientoFlatDto;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import com.loloyta.dto.MovimientoResumenDto;
import com.loloyta.model.*;
import com.loloyta.repository.AlmacenesRepository;
import com.loloyta.repository.DetalleMermaRepository;
import com.loloyta.repository.DetalleMovimientoRepository;
import com.loloyta.repository.MovimientoRepository;
import com.loloyta.repository.OrdenCompraRepository;
import com.loloyta.repository.ProductoRepository;
import com.loloyta.repository.SalidaRepository;
import com.loloyta.repository.UsuarioRepository;
import com.loloyta.service.MovimientoService;
import com.loloyta.dto.MovimientoDetalleDto;
import com.loloyta.dto.MovimientoDetalleItemDto;
import com.loloyta.repository.DetalleOrdenCompraRepository;
import com.loloyta.repository.DetalleSalidaRepository;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MovimientoServiceImpl implements MovimientoService {

    @Autowired
    private MovimientoRepository repository;
    
    @Autowired
    private DetalleMovimientoRepository detalleMovimientoRepository;

    @Autowired
    private ProductoRepository productoRepository;

    @Autowired
    private AlmacenesRepository almacenesRepository;

    @Autowired
    private OrdenCompraRepository ordenCompraRepository;

    @Autowired
    private SalidaRepository salidaRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;
    
    @Autowired
    private DetalleOrdenCompraRepository detalleOrdenCompraRepository;

    @Autowired
    private DetalleSalidaRepository detalleSalidaRepository;
    
    @Autowired
    private DetalleMermaRepository detalleMermaRepository;

    @Autowired
    private com.loloyta.repository.MermaRepository mermaRepository;

    @Autowired
    private com.loloyta.repository.AnulacionRepository anulacionRepository;

    @Override
    public List<Movimiento> listar() {
        return repository.findAll();
    }

    @Override
    @Transactional(readOnly = true)
    public List<MovimientoResumenDto> listarResumen() {

        List<Long> ids = repository.findTopMovimientoIds(PageRequest.of(0, 300));

        if (ids.isEmpty()) return new ArrayList<>();

        List<MovimientoFlatDto> movimientos = repository.findFlatResumenByIds(ids);
        Map<String, List<MovimientoFlatDto>> agrupados = movimientos.stream()
                .collect(Collectors.groupingBy(m -> {
                    if (m.getOrdenCompraId() != null) {
                        return "OC-" + m.getOrdenCompraId();
                    } else if (m.getSalidaId() != null) {
                        return "SAL-" + m.getSalidaId();
                    } else if (m.getMermaId() != null) {
                        return "MER-" + m.getMermaId();
                    } else {
                        return "OTRO-" + m.getId();
                    }
                }));

        List<MovimientoResumenDto> resumen = new ArrayList<>();

        for (Map.Entry<String, List<MovimientoFlatDto>> entry : agrupados.entrySet()) {
            List<MovimientoFlatDto> lista = entry.getValue();
            MovimientoFlatDto primero = lista.get(0);

            BigDecimal importeTotal = BigDecimal.ZERO;

            for (MovimientoFlatDto m : lista) {
                BigDecimal cantidad = m.getCantidad() != null ? m.getCantidad() : BigDecimal.ZERO;
                BigDecimal precio = m.getPrecioActual() != null ? m.getPrecioActual() : BigDecimal.ZERO;
                importeTotal = importeTotal.add(cantidad.multiply(precio));
            }

            String usuarioNombre = "-";
            if (primero.getUsuarioNombre() != null || primero.getUsuarioApellido() != null) {
                String nombreCompleto = java.util.stream.Stream
                        .of(primero.getUsuarioNombre(), primero.getUsuarioApellido())
                        .filter(Objects::nonNull)
                        .collect(Collectors.joining(" "));
                usuarioNombre = nombreCompleto.isBlank() ? primero.getUsuarioUsername() : nombreCompleto;
            } else if (primero.getUsuarioUsername() != null) {
                usuarioNombre = primero.getUsuarioUsername();
            }

            resumen.add(new MovimientoResumenDto(
                    primero.getTipo(),
                    primero.getFecha(),
                    entry.getKey(),
                    lista.size(),
                    importeTotal,
                    usuarioNombre
            ));
        }

        resumen.sort((a, b) -> b.getFecha().compareTo(a.getFecha()));
        return resumen;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<MovimientoResumenDto> listarResumenFiltrado(String tipo,
                                                            LocalDateTime fechaDesde,
                                                            LocalDateTime fechaHasta,
                                                            Pageable pageable) {
        String tipoNormalizado = normalizarTipo(tipo);

        List<Long> ids = repository.findIdsByFilters(tipoEnum(tipoNormalizado), fechaDesde, fechaHasta, pageable);
        if (ids.isEmpty()) {
            return Page.empty(pageable);
        }

        List<MovimientoResumenDto> resumen = construirResumen(ids);
        long total = repository.countByFilters(tipoEnum(tipoNormalizado), fechaDesde, fechaHasta);

        return new PageImpl<>(resumen, pageable, total);
    }

    @Override
    @Transactional(readOnly = true)
    public org.springframework.data.domain.Page<com.loloyta.dto.ProductoGastoDto> listarGastosPorProducto(LocalDateTime fechaDesde,
                                                                                                         LocalDateTime fechaHasta,
                                                                                                         String productoNombre,
                                                                                                         Long almacenId,
                                                                                                         Pageable pageable) {
        return detalleSalidaRepository.findGastosPorProducto(fechaDesde, fechaHasta, productoNombre, almacenId, pageable);
    }

    private String normalizarTipo(String tipo) {
        if (tipo == null || tipo.isBlank() || "TODOS".equalsIgnoreCase(tipo) || "ALL".equalsIgnoreCase(tipo)) {
            return null;
        }
        return tipo.trim().toUpperCase(Locale.ROOT);
    }

    private List<MovimientoResumenDto> construirResumen(List<Long> ids) {
        List<MovimientoFlatDto> movimientos = repository.findFlatResumenByIds(ids);

        Map<String, List<MovimientoFlatDto>> agrupados = movimientos.stream()
                .collect(Collectors.groupingBy(m -> {
                    if (m.getOrdenCompraId() != null) {
                        return "OC-" + m.getOrdenCompraId();
                    } else if (m.getSalidaId() != null) {
                        return "SAL-" + m.getSalidaId();
                    } else if (m.getMermaId() != null) {
                        return "MER-" + m.getMermaId();
                    } else {
                        return "OTRO-" + m.getId();
                    }
                }));

        List<MovimientoResumenDto> resumen = new ArrayList<>();

        for (Map.Entry<String, List<MovimientoFlatDto>> entry : agrupados.entrySet()) {
            List<MovimientoFlatDto> lista = entry.getValue();
            MovimientoFlatDto primero = lista.get(0);

            BigDecimal importeTotal = BigDecimal.ZERO;
            for (MovimientoFlatDto m : lista) {
                BigDecimal cantidad = m.getCantidad() != null ? m.getCantidad() : BigDecimal.ZERO;
                BigDecimal precio = m.getPrecioActual() != null ? m.getPrecioActual() : BigDecimal.ZERO;
                importeTotal = importeTotal.add(cantidad.multiply(precio));
            }

            String usuarioNombre = "-";
            if (primero.getUsuarioNombre() != null || primero.getUsuarioApellido() != null) {
                String nombreCompleto = java.util.stream.Stream
                        .of(primero.getUsuarioNombre(), primero.getUsuarioApellido())
                        .filter(Objects::nonNull)
                        .collect(Collectors.joining(" "));
                usuarioNombre = nombreCompleto.isBlank() ? primero.getUsuarioUsername() : nombreCompleto;
            } else if (primero.getUsuarioUsername() != null) {
                usuarioNombre = primero.getUsuarioUsername();
            }

            resumen.add(new MovimientoResumenDto(
                    primero.getTipo(),
                    primero.getFecha(),
                    entry.getKey(),
                    lista.size(),
                    importeTotal,
                    usuarioNombre
            ));
        }

        resumen.sort((a, b) -> b.getFecha().compareTo(a.getFecha()));
        return resumen;
    }

    @Override
    public Movimiento registrarIngreso(Long productoId, Long almacenId, BigDecimal cantidad, Long ordenId, Long usuarioId) {

        Movimiento m = new Movimiento();

        m.setTipo(TipoMovimiento.INGRESO);
        m.setCantidad(cantidad);
        m.setFecha(LocalDateTime.now());

        m.setProducto(productoRepository.findById(productoId).orElse(null));
        m.setAlmacen(almacenesRepository.findById(almacenId).orElse(null));
        m.setOrdenCompra(ordenCompraRepository.findById(ordenId).orElse(null));
        m.setUsuario(usuarioRepository.findById(usuarioId).orElse(null));

        return repository.save(m);
    }

    @Override
    public Movimiento registrarSalida(Long productoId, Long almacenId, BigDecimal cantidad, Long salidaId, Long usuarioId) {

        Movimiento m = new Movimiento();

        m.setTipo(TipoMovimiento.SALIDA);
        m.setCantidad(cantidad);
        m.setFecha(LocalDateTime.now());

        m.setProducto(productoRepository.findById(productoId).orElse(null));
        m.setAlmacen(almacenesRepository.findById(almacenId).orElse(null));
        m.setSalida(salidaRepository.findById(salidaId).orElse(null));
        m.setUsuario(usuarioRepository.findById(usuarioId).orElse(null));

        return repository.save(m);
    }
    
    @Override
    public MovimientoDetalleDto obtenerDetallePorReferencia(String referencia) {
        if (referencia == null || referencia.isBlank()) {
            throw new RuntimeException("Referencia inválida");
        }

        List<Movimiento> grupo = new ArrayList<>();

        if (referencia.startsWith("OC-")) {
            try {
                Long ordenId = Long.parseLong(referencia.substring(3));
                grupo = repository.findByOrdenCompraId(ordenId);
            } catch (NumberFormatException ignored) {
            }
        } else if (referencia.startsWith("SAL-")) {
            try {
                Long salidaId = Long.parseLong(referencia.substring(4));
                grupo = repository.findBySalidaId(salidaId);
            } catch (NumberFormatException ignored) {
            }
        } else if (referencia.startsWith("MER-")) {
            try {
                Long mermaId = Long.parseLong(referencia.substring(4));
                grupo = repository.findByMermaId(mermaId);
            } catch (NumberFormatException ignored) {
            }
        } else {
            List<Movimiento> movimientos = repository.findAll();
            grupo = movimientos.stream()
                    .filter(m -> {
                        if (m.getOrdenCompra() != null) {
                            return referencia.equals("OC-" + m.getOrdenCompra().getId());
                        } else if (m.getSalida() != null) {
                            return referencia.equals("SAL-" + m.getSalida().getId());
                        } else if (m.getMerma() != null) {
                            return referencia.equals("MER-" + m.getMerma().getId());
                        } else {
                            return referencia.equals("OTRO-" + m.getId());
                        }
                    })
                    .collect(Collectors.toList());
        }

        if (grupo.isEmpty()) {
            throw new RuntimeException("No se encontró el movimiento con referencia: " + referencia);
        }

        Movimiento primero = grupo.get(0);

        MovimientoDetalleDto dto = new MovimientoDetalleDto();
        dto.setReferencia(referencia);
        dto.setTipo(nombreEnum(primero.getTipo()));
        dto.setFecha(primero.getFecha());
        dto.setAlmacenNombre(primero.getAlmacen() != null ? primero.getAlmacen().getNombre() : null);
        dto.setAlmacenDestinoNombre(
        	    primero.getAlmacenDestino() != null ? primero.getAlmacenDestino().getNombre() : null
        	);
        Usuario u = primero.getUsuario();

        if (u != null) {
            String nombreCompleto = java.util.stream.Stream
                    .of(u.getNombre(), u.getApellido())
                    .filter(Objects::nonNull)
                    .collect(Collectors.joining(" "));

            dto.setUsuarioNombre(nombreCompleto.isBlank() ? u.getUsername() : nombreCompleto);
        } else {
            dto.setUsuarioNombre(null);
        }
        dto.setTotalItems(grupo.size());

        List<MovimientoDetalleItemDto> items = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;

        if (primero.getOrdenCompra() != null) {
            OrdenCompra oc = primero.getOrdenCompra();

            dto.setOrdenCompraId(oc.getId());
            dto.setOrdenCompraFecha(oc.getFecha());
            dto.setOrdenCompraMetodoPago(nombreEnum(oc.getMetodoPago()));
            dto.setOrdenCompraMontoTotal(oc.getMontoTotal());
            dto.setOrdenCompraEstado(nombreEnum(oc.getEstado()));

            List<DetalleOrdenCompra> detalles = detalleOrdenCompraRepository.findByOrdenCompraId(oc.getId());

            for (DetalleOrdenCompra d : detalles) {
                Producto p = d.getProducto();

                BigDecimal cantidad = d.getCantidad() != null ? d.getCantidad() : BigDecimal.ZERO;
                BigDecimal precio = d.getPrecioUnitario() != null ? d.getPrecioUnitario() : BigDecimal.ZERO;
                BigDecimal importe = cantidad.multiply(precio);

                MovimientoDetalleItemDto item = new MovimientoDetalleItemDto();
                item.setProductoId(p.getId());
                item.setProductoNombre(p.getNombre());
                item.setDescripcion(p.getDescripcion());
                item.setCategoria(p.getCategoria() != null ? p.getCategoria().getNombre() : null);
                item.setUnidadMedida(p.getUnidadMedida());
                item.setStockMinimo(p.getStockMinimo());
                item.setActivo(p.getActivo());
                item.setPrecioActual(precio);
                item.setCantidad(cantidad);
                item.setImporte(importe);
                item.setMetodoPago(nombreEnum(d.getMetodoPago()));
                // El proveedor de la compra, congelado: no se vuelve a consultar
                // el que tenga el producto hoy.
                item.setProveedorNombre(d.getProveedor() != null ? d.getProveedor().getNombre()
                        : (oc.getProveedor() != null ? oc.getProveedor().getNombre() : null));

                items.add(item);
                total = total.add(importe);
            }
        }

        else if (primero.getSalida() != null && primero.getTipo() != TipoMovimiento.TRASPASO) {
            Salida salida = primero.getSalida();

            dto.setSalidaId(salida.getId());
            dto.setSalidaFecha(salida.getFecha());
            dto.setSalidaEstado(nombreEnum(salida.getEstado()));
            dto.setLocalDestinoNombre(
                    salida.getLocales() != null ? salida.getLocales().getNombre() : null
            );

            dto.setAreasDestino(salida.getAreasDestino());

            List<DetalleSalida> detalles = detalleSalidaRepository.findBySalidaId(salida.getId());

            for (DetalleSalida d : detalles) {
                Producto p = d.getProducto();

                BigDecimal cantidad = d.getCantidadDespacho() != null ? d.getCantidadDespacho() : BigDecimal.ZERO;
                BigDecimal precio = p.getPrecioActual() != null
                        ? p.getPrecioActual()
                        : BigDecimal.ZERO;
                BigDecimal importe = cantidad.multiply(precio);

                MovimientoDetalleItemDto item = new MovimientoDetalleItemDto();
                item.setProductoId(p.getId());
                item.setProductoNombre(p.getNombre());
                item.setDescripcion(p.getDescripcion());
                item.setCategoria(p.getCategoria() != null ? p.getCategoria().getNombre() : null);
                item.setUnidadMedida(p.getUnidadMedida());
                item.setStockMinimo(p.getStockMinimo());
                item.setActivo(p.getActivo());
                item.setPrecioActual(p.getPrecioActual());
                item.setCantidad(cantidad);
                item.setImporte(importe);

                items.add(item);
                total = total.add(importe);
            }
        }
        
        
        else if (primero.getTipo() == TipoMovimiento.TRASPASO) {

         List<MovimientoDetalleItemDto> itemsTraspaso = new ArrayList<>();

        for (Movimiento movimientoTraspaso : grupo) {
        List<DetalleMovimiento> detallesTraspaso =
                detalleMovimientoRepository.findByMovimientoId(movimientoTraspaso.getId());

        for (DetalleMovimiento d : detallesTraspaso) {
            Producto p = d.getProducto();

            MovimientoDetalleItemDto item = new MovimientoDetalleItemDto();

            item.setProductoId(p.getId());
            item.setProductoNombre(p.getNombre());
            item.setDescripcion(p.getDescripcion());
            item.setCategoria(p.getCategoria() != null ? p.getCategoria().getNombre() : null);
            item.setUnidadMedida(p.getUnidadMedida());

            item.setCantidad(d.getCantidad());

            item.setStockAntesOrigen(d.getStockAntesOrigen());
            item.setStockDespuesOrigen(d.getStockDespuesOrigen());
            item.setStockAntesDestino(d.getStockAntesDestino());
            item.setStockDespuesDestino(d.getStockDespuesDestino());

            BigDecimal precio = p.getPrecioActual() != null
                    ? p.getPrecioActual()
                    : BigDecimal.ZERO;

            BigDecimal importe = d.getCantidad() != null
                    ? d.getCantidad().multiply(precio)
                    : BigDecimal.ZERO;

            item.setPrecioActual(p.getPrecioActual());
            item.setImporte(importe);

            items.add(item);
            itemsTraspaso.add(item);
            total = total.add(importe);
        }
    }

    dto.setProductos(itemsTraspaso);
    dto.setDetallesTraspaso(itemsTraspaso);
}
        
        
        
        else if (primero.getMerma() != null) {
            Merma merma = primero.getMerma();

            dto.setMermaId(merma.getId());
            dto.setMermaFecha(merma.getFecha());
            dto.setMermaEstado(nombreEnum(merma.getEstado()));
            dto.setMermaObservacion(merma.getObservacion());

            if (merma.getMotivo() != null) {
                dto.setMotivoMermaNombre(merma.getMotivo().getNombre());
                dto.setMotivoMermaDescripcion(merma.getMotivo().getDescripcion());
            }

            List<DetalleMerma> detalles = detalleMermaRepository.findByMermaId(merma.getId());

            for (DetalleMerma d : detalles) {
                Producto p = d.getProducto();

                BigDecimal cantidad = d.getCantidad() != null ? d.getCantidad() : BigDecimal.ZERO;
                BigDecimal precio = p.getPrecioActual() != null
                        ? p.getPrecioActual()
                        : BigDecimal.ZERO;
                BigDecimal importe = cantidad.multiply(precio);

                MovimientoDetalleItemDto item = new MovimientoDetalleItemDto();
                item.setProductoId(p.getId());
                item.setProductoNombre(p.getNombre());
                item.setDescripcion(p.getDescripcion());
                item.setCategoria(p.getCategoria() != null ? p.getCategoria().getNombre() : null);
                item.setUnidadMedida(p.getUnidadMedida());
                item.setStockMinimo(p.getStockMinimo());
                item.setActivo(p.getActivo());
                item.setPrecioActual(p.getPrecioActual());
                item.setCantidad(cantidad);
                item.setImporte(importe);
                item.setMetodoPago(null);

                if (d.getMotivo() != null) {
                    item.setMotivoMermaNombre(d.getMotivo().getNombre());
                    item.setMotivoMermaDescripcion(d.getMotivo().getDescripcion());
                }

                items.add(item);
                total = total.add(importe);
            }
        }

        // El ajuste de una anulacion no cuelga de ningun documento: su historia
        // esta en la tabla de anulaciones y en el detalle del propio movimiento.
        else if (primero.getTipo() == TipoMovimiento.AJUSTE
                && primero.getReferenciaTipo() != null
                && primero.getReferenciaTipo().startsWith("ANULACION_")) {

            String tipoDocumento = primero.getReferenciaTipo().substring("ANULACION_".length());
            dto.setAnulacionDocumentoTipo(tipoDocumento);
            dto.setAnulacionDocumentoId(primero.getReferenciaId());

            anulacionRepository.findByDocumentoTipoAndDocumentoId(
                    com.loloyta.model.enums.TipoDocumentoAnulable.valueOf(tipoDocumento),
                    primero.getReferenciaId()).ifPresent(a -> {
                dto.setAnulacionMotivo(a.getMotivo());
                dto.setAnulacionFecha(a.getFecha());
                dto.setAnulacionUsuarioNombre(nombreCompleto(a.getUsuario()));
            });

            dto.setAnulacionDocumentoFecha(fechaDelDocumentoAnulado(tipoDocumento, primero.getReferenciaId()));

            for (Movimiento mov : grupo) {
                for (DetalleMovimiento d : detalleMovimientoRepository.findByMovimientoId(mov.getId())) {
                    Producto p = d.getProducto();
                    BigDecimal cantidad = mov.getCantidad() != null ? mov.getCantidad() : d.getCantidad();
                    BigDecimal precio = mov.getPrecioUnitario() != null ? mov.getPrecioUnitario()
                            : (p.getPrecioActual() == null ? BigDecimal.ZERO : p.getPrecioActual());

                    MovimientoDetalleItemDto item = new MovimientoDetalleItemDto();
                    item.setProductoId(p.getId());
                    item.setProductoNombre(p.getNombre());
                    item.setDescripcion(p.getDescripcion());
                    item.setCategoria(p.getCategoria() != null ? p.getCategoria().getNombre() : null);
                    item.setUnidadMedida(p.getUnidadMedida());
                    item.setStockMinimo(p.getStockMinimo());
                    item.setActivo(p.getActivo());
                    item.setPrecioActual(precio);
                    item.setCantidad(cantidad);
                    item.setImporte(cantidad.multiply(precio));
                    item.setStockAntesOrigen(d.getStockAntesOrigen());
                    item.setStockDespuesOrigen(d.getStockDespuesOrigen());

                    items.add(item);
                    total = total.add(cantidad.multiply(precio));
                }
            }
        }

        dto.setProductos(items);
        dto.setImporteTotalCalculado(total);

        return dto;
    }

    /** Los DTOs exponen estados y tipos como texto para el front. */
    /** La fecha del documento que se anulo, para contar cuando ocurrio el error. */
    private LocalDateTime fechaDelDocumentoAnulado(String tipo, Long id) {
        if (id == null) return null;
        return switch (tipo) {
            case "ORDEN_COMPRA" -> ordenCompraRepository.findById(id).map(OrdenCompra::getFecha).orElse(null);
            case "SALIDA" -> salidaRepository.findById(id).map(Salida::getFecha).orElse(null);
            case "MERMA" -> mermaRepository.findById(id).map(Merma::getFecha).orElse(null);
            default -> null;
        };
    }

    private static String nombreCompleto(Usuario u) {
        if (u == null) return null;
        String completo = ((u.getNombre() == null ? "" : u.getNombre()) + " "
                + (u.getApellido() == null ? "" : u.getApellido())).trim();
        return completo.isBlank() ? u.getUsername() : completo;
    }

    private static String nombreEnum(Enum<?> valor) {
        return valor == null ? null : valor.name();
    }

    /** El filtro llega como texto desde el front; vacio o desconocido significa "todos". */
    private static TipoMovimiento tipoEnum(String tipo) {
        if (tipo == null || tipo.isBlank()) return null;
        try {
            return TipoMovimiento.valueOf(tipo.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
