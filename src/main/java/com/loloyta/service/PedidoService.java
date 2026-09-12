package com.loloyta.service;

import com.loloyta.config.auditoria.UsuarioActual;
import com.loloyta.model.*;
import com.loloyta.model.enums.*;
import com.loloyta.repository.*;
import com.loloyta.service.eventos.PedidoCobradoEvent;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Cuenta de mesa de principio a fin: comandas a cocina, estados del KDS, cobro con
 * varios pagos y comprobante, anulacion y cambio de mesa.
 */
@Service
public class PedidoService {

    /** Monto desde el cual SUNAT exige identificar al cliente en una boleta. */
    private static final BigDecimal LIMITE_BOLETA_SIN_DOCUMENTO = new BigDecimal("700");

    public record PagoSolicitud(MetodoPago metodo, BigDecimal monto, BigDecimal montoRecibido, String referencia) { }

    public record ComprobanteSolicitud(TipoComprobante tipo, TipoDocumento tipoDocumento, String numeroDocumento,
                                       String nombre, String direccion) { }

    public record CobroSolicitud(List<PagoSolicitud> pagos, BigDecimal descuento, ComprobanteSolicitud comprobante) { }

    private final PedidoRepository pedidoRepository;
    private final PedidoDetalleRepository detalleRepository;
    private final PagoRepository pagoRepository;
    private final MesaRestauranteRepository mesaRepository;
    private final CartaRepository cartaRepository;
    private final ClienteService clienteService;
    private final ComprobanteService comprobanteService;
    private final CajaService cajaService;
    private final ConfiguracionService configuracionService;
    private final ApplicationEventPublisher eventos;

    public PedidoService(PedidoRepository pedidoRepository, PedidoDetalleRepository detalleRepository,
                         PagoRepository pagoRepository, MesaRestauranteRepository mesaRepository,
                         CartaRepository cartaRepository, ClienteService clienteService,
                         ComprobanteService comprobanteService, CajaService cajaService,
                         ConfiguracionService configuracionService, ApplicationEventPublisher eventos) {
        this.pedidoRepository = pedidoRepository;
        this.detalleRepository = detalleRepository;
        this.pagoRepository = pagoRepository;
        this.mesaRepository = mesaRepository;
        this.cartaRepository = cartaRepository;
        this.clienteService = clienteService;
        this.comprobanteService = comprobanteService;
        this.cajaService = cajaService;
        this.configuracionService = configuracionService;
        this.eventos = eventos;
    }

    // =====================================================================
    //  Cuenta de la mesa
    // =====================================================================

    @Transactional(readOnly = true)
    public Map<String, Object> cuentaDeMesa(Long mesaId) {
        MesaRestaurante mesa = mesa(mesaId);
        Optional<Pedido> abierto = pedidoRepository.findFirstByMesaIdAndEstadoOrderByIdDesc(mesaId, EstadoPedido.ABIERTO);

        Map<String, Object> cuenta = new LinkedHashMap<>();
        cuenta.put("mesaId", mesa.getId());
        cuenta.put("numeroMesa", mesa.getNumero());
        cuenta.put("pedido", abierto.map(this::resumenPedido).orElse(null));
        cuenta.put("items", abierto.map(p -> detalleRepository.findByPedidoIdAndAnuladoFalseOrderByIdAsc(p.getId())
                .stream().map(this::comanda).toList()).orElse(List.of()));
        return cuenta;
    }

    /** Estado de todas las mesas para el plano del mozo: libres u ocupadas y con cuanto. */
    @Transactional(readOnly = true)
    public List<Map<String, Object>> estadoMesas() {
        return pedidoRepository.findByEstadoAndMesaIsNotNull(EstadoPedido.ABIERTO).stream().map(p -> {
            Map<String, Object> fila = new LinkedHashMap<>();
            fila.put("mesaId", p.getMesa().getId());
            fila.put("pedidoId", p.getId());
            fila.put("total", p.getTotal());
            fila.put("items", detalleRepository.findByPedidoIdAndAnuladoFalseOrderByIdAsc(p.getId()).size());
            fila.put("desde", p.getFechaApertura());
            return fila;
        }).toList();
    }

    @Transactional
    public Map<String, Object> agregarItem(Long mesaId, Long cartaId, String nombre, BigDecimal precio, String nota) {
        Pedido pedido = pedidoAbiertoOCrear(mesaId);

        PedidoDetalle detalle = new PedidoDetalle();
        detalle.setPedido(pedido);

        if (cartaId != null) {
            // Nombre y precio salen de la carta, nunca del navegador
            Carta item = cartaRepository.findById(cartaId)
                    .orElseThrow(() -> new IllegalStateException("El item de la carta no existe."));
            if (!item.isDisponible()) {
                throw new IllegalStateException(item.getNombre() + " no esta disponible.");
            }
            detalle.setCartaId(item.getId());
            detalle.setNombre(item.getNombre());
            detalle.setPrecioUnitario(item.getPrecio());
        } else {
            if (nombre == null || nombre.isBlank() || precio == null || precio.signum() < 0) {
                throw new IllegalStateException("Indica el platillo y su precio.");
            }
            detalle.setNombre(nombre.trim());
            detalle.setPrecioUnitario(precio);
        }

        detalle.setNota(vacioANull(nota));
        detalle.setCantidad(BigDecimal.ONE);
        detalle.recalcularSubtotal();
        detalleRepository.save(detalle);

        recalcularTotales(pedido);
        return comanda(detalle);
    }

    @Transactional
    public Map<String, Object> actualizarItem(Long detalleId, String nombre, String nota) {
        PedidoDetalle detalle = detalle(detalleId);
        if (!detalle.isEditable()) {
            throw new IllegalStateException("Cocina ya tomo este platillo; ya no se puede modificar.");
        }

        boolean cambioDePlatillo = nombre != null && !nombre.isBlank() && !nombre.trim().equals(detalle.getNombre());
        if (cambioDePlatillo) {
            Optional<Carta> item = cartaRepository.findAll().stream()
                    .filter(c -> c.getNombre() != null && c.getNombre().equalsIgnoreCase(nombre.trim()))
                    .findFirst();
            detalle.setNombre(nombre.trim());
            item.ifPresent(c -> {
                detalle.setCartaId(c.getId());
                detalle.setPrecioUnitario(c.getPrecio());
            });
            // El comensal vuelve a esperar desde cero
            detalle.reiniciarContador();
        }

        detalle.setNota(vacioANull(nota));
        detalle.recalcularSubtotal();
        detalleRepository.save(detalle);
        recalcularTotales(detalle.getPedido());
        return comanda(detalle);
    }

    @Transactional
    public Map<String, Object> anularItem(Long detalleId) {
        PedidoDetalle detalle = detalle(detalleId);
        if (!detalle.isEditable()) {
            throw new IllegalStateException("Cocina ya tomo este platillo; no se puede quitar de la cuenta.");
        }
        detalle.setAnulado(true);
        detalleRepository.save(detalle);
        recalcularTotales(detalle.getPedido());
        return comanda(detalle);
    }

    // =====================================================================
    //  Panel de cocina (KDS)
    // =====================================================================

    @Transactional(readOnly = true)
    public Page<Map<String, Object>> listarCocina(EstadoCocina estado, Integer numeroMesa, boolean soloUrgentes, int page, int size) {
        Sort orden = Sort.by(Sort.Order.asc("fechaEnvio"), Sort.Order.asc("id"));
        return detalleRepository.findAll(filtroCocina(estado, numeroMesa, soloUrgentes), PageRequest.of(page, size, orden))
                .map(this::comanda);
    }

    public long contarUrgentes() {
        return detalleRepository.contarUrgentes(limiteUrgencia());
    }

    @Transactional
    public List<Map<String, Object>> cambiarEstadoCocina(List<Long> ids, EstadoCocina estado) {
        if (ids == null || ids.isEmpty()) return List.of();
        List<PedidoDetalle> detalles = detalleRepository.findAllById(ids);
        detalles.forEach(d -> d.cambiarEstadoCocina(estado));
        return detalleRepository.saveAll(detalles).stream().map(this::comanda).toList();
    }

    private Specification<PedidoDetalle> filtroCocina(EstadoCocina estado, Integer numeroMesa, boolean soloUrgentes) {
        return (root, query, cb) -> {
            Join<PedidoDetalle, Pedido> pedido = root.join("pedido");
            List<Predicate> condiciones = new ArrayList<>();
            condiciones.add(cb.isFalse(root.get("anulado")));
            condiciones.add(cb.equal(pedido.get("estado"), EstadoPedido.ABIERTO));

            if (estado != null) {
                condiciones.add(cb.equal(root.get("estadoCocina"), estado));
            }
            if (numeroMesa != null && numeroMesa > 0) {
                Join<Pedido, MesaRestaurante> mesa = pedido.join("mesa", JoinType.LEFT);
                condiciones.add(cb.equal(mesa.get("numero"), numeroMesa));
            }
            if (soloUrgentes) {
                condiciones.add(cb.notEqual(root.get("estadoCocina"), EstadoCocina.LISTO));
                condiciones.add(cb.isNotNull(root.get("fechaEnvio")));
                condiciones.add(cb.lessThanOrEqualTo(root.get("fechaEnvio"), limiteUrgencia()));
            }
            return cb.and(condiciones.toArray(new Predicate[0]));
        };
    }

    private LocalDateTime limiteUrgencia() {
        return LocalDateTime.now().minusMinutes(configuracionService.entero(ConfiguracionService.KDS_MINUTOS_ALERTA, 15));
    }

    // =====================================================================
    //  Cobro
    // =====================================================================

    @Transactional
    public Map<String, Object> cobrar(Long pedidoId, CobroSolicitud solicitud) {
        Pedido pedido = pedidoRepository.bloquear(pedidoId)
                .orElseThrow(() -> new IllegalStateException("La cuenta no existe."));
        if (pedido.getEstado() != EstadoPedido.ABIERTO) {
            throw new IllegalStateException("La cuenta ya fue " + pedido.getEstado().name().toLowerCase() + ".");
        }

        List<PedidoDetalle> items = detalleRepository.findByPedidoIdAndAnuladoFalseOrderByIdAsc(pedidoId);
        if (items.isEmpty()) {
            throw new IllegalStateException("La cuenta no tiene platillos para cobrar.");
        }

        recalcularTotales(pedido);
        BigDecimal descuento = solicitud.descuento() == null ? BigDecimal.ZERO : solicitud.descuento().setScale(2, RoundingMode.HALF_UP);
        if (descuento.signum() < 0 || descuento.compareTo(pedido.getSubtotal()) > 0) {
            throw new IllegalStateException("El descuento no es valido.");
        }
        pedido.setDescuento(descuento);
        pedido.setTotal(pedido.getSubtotal().subtract(descuento));

        // ---- pagos ----
        if (solicitud.pagos() == null || solicitud.pagos().isEmpty()) {
            throw new IllegalStateException("Registra al menos un pago.");
        }
        BigDecimal sumaPagos = BigDecimal.ZERO;
        for (PagoSolicitud pago : solicitud.pagos()) {
            if (pago.metodo() == null) throw new IllegalStateException("Selecciona el metodo de cada pago.");
            if (pago.monto() == null || pago.monto().signum() <= 0) throw new IllegalStateException("Cada pago debe ser mayor a cero.");
            if (pago.metodo() == MetodoPago.EFECTIVO && pago.montoRecibido() != null && pago.montoRecibido().compareTo(pago.monto()) < 0) {
                throw new IllegalStateException("El efectivo recibido no cubre el monto del pago.");
            }
            sumaPagos = sumaPagos.add(pago.monto());
        }
        if (sumaPagos.setScale(2, RoundingMode.HALF_UP).compareTo(pedido.getTotal().setScale(2, RoundingMode.HALF_UP)) != 0) {
            throw new IllegalStateException("Los pagos (S/ " + sumaPagos.setScale(2, RoundingMode.HALF_UP)
                    + ") no coinciden con el total de la cuenta (S/ " + pedido.getTotal().setScale(2, RoundingMode.HALF_UP) + ").");
        }

        Optional<CajaTurno> caja = cajaService.turnoAbierto(pedido.getSedeId());
        if (caja.isEmpty() && configuracionService.booleano(ConfiguracionService.CAJA_REQUERIR_TURNO, false)) {
            throw new IllegalStateException("Abre la caja antes de cobrar.");
        }

        // ---- cliente y comprobante ----
        ComprobanteSolicitud datosComprobante = solicitud.comprobante();
        TipoComprobante tipo = datosComprobante != null && datosComprobante.tipo() != null
                ? datosComprobante.tipo()
                : TipoComprobante.valueOf(configuracionService.texto(ConfiguracionService.COMPROBANTE_POR_DEFECTO, "TICKET"));

        TipoDocumento tipoDocumento = datosComprobante == null ? null : datosComprobante.tipoDocumento();
        if (tipo == TipoComprobante.FACTURA && tipoDocumento != TipoDocumento.RUC) {
            throw new IllegalStateException("La factura requiere el RUC del cliente.");
        }
        if (tipo == TipoComprobante.BOLETA && pedido.getTotal().compareTo(LIMITE_BOLETA_SIN_DOCUMENTO) >= 0
                && (tipoDocumento == null || tipoDocumento == TipoDocumento.SIN_DOCUMENTO)) {
            throw new IllegalStateException("Las boletas desde S/ 700 requieren el documento del cliente.");
        }

        Cliente cliente = datosComprobante == null
                ? clienteService.clientesVarios()
                : clienteService.buscarOCrear(tipoDocumento, datosComprobante.numeroDocumento(),
                        datosComprobante.nombre(), datosComprobante.direccion());

        // ---- registrar ----
        Long usuarioId = UsuarioActual.id().orElse(null);
        LocalDateTime ahora = LocalDateTime.now();
        BigDecimal vueltoTotal = BigDecimal.ZERO;

        for (PagoSolicitud datos : solicitud.pagos()) {
            Pago pago = new Pago();
            pago.setPedidoId(pedido.getId());
            pago.setMetodo(datos.metodo());
            pago.setMonto(datos.monto());
            pago.setReferencia(vacioANull(datos.referencia()));
            pago.setCajaTurnoId(caja.map(CajaTurno::getId).orElse(null));
            pago.setUsuarioId(usuarioId);
            pago.setFecha(ahora);
            if (datos.metodo() == MetodoPago.EFECTIVO && datos.montoRecibido() != null) {
                pago.setMontoRecibido(datos.montoRecibido());
                pago.setVuelto(datos.montoRecibido().subtract(datos.monto()));
                vueltoTotal = vueltoTotal.add(pago.getVuelto());
            }
            pagoRepository.save(pago);
        }

        pedido.setClienteId(cliente.getId());
        pedido.setEstado(EstadoPedido.CERRADO);
        pedido.setFechaCierre(ahora);
        pedidoRepository.save(pedido);

        Comprobante comprobante = comprobanteService.emitir(pedido, tipo, cliente);

        eventos.publishEvent(new PedidoCobradoEvent(pedido.getId(), pedido.getSedeId()));

        Map<String, Object> resultado = new LinkedHashMap<>();
        resultado.put("pedido", resumenPedido(pedido));
        resultado.put("comprobanteId", comprobante.getId());
        resultado.put("comprobanteNumero", comprobante.getNumero());
        resultado.put("vuelto", vueltoTotal);
        resultado.put("cajaTurnoId", caja.map(CajaTurno::getId).orElse(null));
        return resultado;
    }

    @Transactional
    public Map<String, Object> anularPedido(Long pedidoId, String motivo) {
        if (motivo == null || motivo.trim().length() < 5) {
            throw new IllegalStateException("Indica el motivo de la anulacion (minimo 5 caracteres).");
        }
        Pedido pedido = pedidoRepository.bloquear(pedidoId)
                .orElseThrow(() -> new IllegalStateException("La cuenta no existe."));
        if (pedido.getEstado() != EstadoPedido.ABIERTO) {
            throw new IllegalStateException("Solo se pueden anular cuentas abiertas.");
        }

        detalleRepository.findByPedidoIdAndAnuladoFalseOrderByIdAsc(pedidoId).forEach(d -> {
            d.setAnulado(true);
            detalleRepository.save(d);
        });
        pedido.setEstado(EstadoPedido.ANULADO);
        pedido.setMotivoAnulacion(motivo.trim());
        pedido.setFechaCierre(LocalDateTime.now());
        return resumenPedido(pedidoRepository.save(pedido));
    }

    @Transactional
    public Map<String, Object> cambiarMesa(Long mesaOrigenId, Long mesaDestinoId) {
        if (Objects.equals(mesaOrigenId, mesaDestinoId)) {
            throw new IllegalStateException("La mesa destino debe ser distinta.");
        }
        Pedido pedido = pedidoRepository.findFirstByMesaIdAndEstadoOrderByIdDesc(mesaOrigenId, EstadoPedido.ABIERTO)
                .orElseThrow(() -> new IllegalStateException("La mesa de origen no tiene una cuenta abierta."));
        MesaRestaurante destino = mesa(mesaDestinoId);
        if (pedidoRepository.findFirstByMesaIdAndEstadoOrderByIdDesc(mesaDestinoId, EstadoPedido.ABIERTO).isPresent()) {
            throw new IllegalStateException("La mesa " + destino.getNumero() + " ya tiene una cuenta abierta.");
        }
        pedido.setMesa(destino);
        return resumenPedido(pedidoRepository.save(pedido));
    }

    /** Datos para imprimir el comprobante de una cuenta. */
    @Transactional(readOnly = true)
    public Map<String, Object> datosImpresion(Long pedidoId) {
        Pedido pedido = pedidoRepository.findById(pedidoId)
                .orElseThrow(() -> new IllegalStateException("La cuenta no existe."));

        Map<String, Object> datos = new LinkedHashMap<>();
        datos.put("pedido", resumenPedido(pedido));
        datos.put("items", detalleRepository.findByPedidoIdAndAnuladoFalseOrderByIdAsc(pedidoId).stream().map(this::comanda).toList());
        datos.put("pagos", pagoRepository.findByPedidoIdOrderByIdAsc(pedidoId));
        datos.put("comprobantes", comprobanteService.porPedido(pedidoId));
        return datos;
    }

    // =====================================================================
    //  Apoyo
    // =====================================================================

    private Pedido pedidoAbiertoOCrear(Long mesaId) {
        MesaRestaurante mesa = mesa(mesaId);
        return pedidoRepository.findFirstByMesaIdAndEstadoOrderByIdDesc(mesaId, EstadoPedido.ABIERTO).orElseGet(() -> {
            Pedido nuevo = new Pedido();
            nuevo.setMesa(mesa);
            nuevo.setSedeId(mesa.getSedeId() != null ? mesa.getSedeId() : configuracionService.sedePrincipalId());
            nuevo.setMozoId(UsuarioActual.id().orElse(null));
            nuevo.setTipo(TipoPedido.MESA);
            nuevo.setEstado(EstadoPedido.ABIERTO);
            nuevo.setFechaApertura(LocalDateTime.now());
            return pedidoRepository.save(nuevo);
        });
    }

    private void recalcularTotales(Pedido pedido) {
        BigDecimal subtotal = detalleRepository.findByPedidoIdAndAnuladoFalseOrderByIdAsc(pedido.getId()).stream()
                .map(PedidoDetalle::getSubtotal)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        pedido.setSubtotal(subtotal);
        pedido.setTotal(subtotal.subtract(pedido.getDescuento() == null ? BigDecimal.ZERO : pedido.getDescuento()).max(BigDecimal.ZERO));
        pedidoRepository.save(pedido);
    }

    private MesaRestaurante mesa(Long mesaId) {
        if (mesaId == null) throw new IllegalStateException("Selecciona una mesa.");
        return mesaRepository.findById(mesaId).orElseThrow(() -> new IllegalStateException("La mesa no existe."));
    }

    private PedidoDetalle detalle(Long id) {
        if (id == null) throw new IllegalStateException("Platillo no indicado.");
        return detalleRepository.findById(id).orElseThrow(() -> new IllegalStateException("El platillo no existe."));
    }

    public Map<String, Object> resumenPedido(Pedido p) {
        Map<String, Object> fila = new LinkedHashMap<>();
        fila.put("id", p.getId());
        fila.put("mesaId", p.getMesa() != null ? p.getMesa().getId() : null);
        fila.put("numeroMesa", p.getNumeroMesa());
        fila.put("estado", p.getEstado().name());
        fila.put("tipo", p.getTipo().name());
        fila.put("fechaApertura", p.getFechaApertura());
        fila.put("fechaCierre", p.getFechaCierre());
        fila.put("subtotal", p.getSubtotal());
        fila.put("descuento", p.getDescuento());
        fila.put("total", p.getTotal());
        fila.put("clienteId", p.getClienteId());
        return fila;
    }

    /** Forma JSON de una comanda: la usan la mesa y el panel de cocina. */
    public Map<String, Object> comanda(PedidoDetalle d) {
        int minutosAlerta = configuracionService.entero(ConfiguracionService.KDS_MINUTOS_ALERTA, 15);
        Long segundos = d.getSegundosEspera();
        Pedido pedido = d.getPedido();

        Map<String, Object> fila = new LinkedHashMap<>();
        fila.put("id", d.getId());
        fila.put("pedidoId", pedido.getId());
        fila.put("mesaId", pedido.getMesa() != null ? pedido.getMesa().getId() : null);
        fila.put("numeroMesa", pedido.getNumeroMesa());
        fila.put("cartaId", d.getCartaId());
        fila.put("nombre", d.getNombre());
        fila.put("detalle", d.getNota());
        fila.put("cantidad", d.getCantidad());
        fila.put("precio", d.getPrecioUnitario());
        fila.put("subtotal", d.getSubtotal());
        fila.put("estado", d.getEstadoCocina().name());
        fila.put("segundosEspera", segundos);
        fila.put("urgente", d.getEstadoCocina() != EstadoCocina.LISTO && segundos != null && segundos >= minutosAlerta * 60L);
        fila.put("activo", d.isEditable());
        fila.put("anulado", d.getAnulado());
        return fila;
    }

    private static String vacioANull(String texto) {
        return texto == null || texto.isBlank() ? null : texto.trim();
    }
}
