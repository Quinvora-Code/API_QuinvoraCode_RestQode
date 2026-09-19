package com.loloyta.service;

import com.loloyta.dto.SugerenciaCompraDto;
import com.loloyta.model.Almacenes;
import com.loloyta.model.Producto;
import com.loloyta.model.Proveedor;
import com.loloyta.model.ProveedorProducto;
import com.loloyta.model.Stock;
import com.loloyta.repository.AlmacenesRepository;
import com.loloyta.repository.DetalleOrdenCompraRepository;
import com.loloyta.repository.MovimientoRepository;
import com.loloyta.repository.ProveedorProductoRepository;
import com.loloyta.repository.ProveedorRepository;
import com.loloyta.repository.StockRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Propone que comprar en un almacen, a partir del consumo real y de lo que demora cada proveedor.
 *
 * Modelo minimo/maximo, el clasico de reposicion:
 *   consumo diario   = lo que salio del almacen en el historial / dias del historial
 *   stock seguridad  = colchon segun que tan irregular es ese consumo
 *   punto de pedido  = consumo diario x dias de entrega + stock seguridad
 *   stock objetivo   = consumo diario x (dias de entrega + dias de cobertura) + stock seguridad
 *   cantidad         = stock objetivo - stock actual - lo que ya viene en camino
 *
 * Se sugiere cuando (stock actual + en camino) <= punto de pedido.
 *
 * Este servicio SOLO calcula y devuelve la propuesta: nunca crea ni modifica ordenes.
 */
@Service
public class SugerenciaCompraService {

    private static final int ESCALA = 3;
    private static final String SIN_PROVEEDOR = "Sin proveedor asignado";

    private final StockRepository stockRepository;
    private final MovimientoRepository movimientoRepository;
    private final DetalleOrdenCompraRepository detalleOrdenRepository;
    private final ProveedorProductoRepository proveedorProductoRepository;
    private final ProveedorRepository proveedorRepository;
    private final AlmacenesRepository almacenesRepository;
    private final ConfiguracionService configuracionService;

    public SugerenciaCompraService(StockRepository stockRepository, MovimientoRepository movimientoRepository,
                                   DetalleOrdenCompraRepository detalleOrdenRepository,
                                   ProveedorProductoRepository proveedorProductoRepository,
                                   ProveedorRepository proveedorRepository, AlmacenesRepository almacenesRepository,
                                   ConfiguracionService configuracionService) {
        this.stockRepository = stockRepository;
        this.movimientoRepository = movimientoRepository;
        this.detalleOrdenRepository = detalleOrdenRepository;
        this.proveedorProductoRepository = proveedorProductoRepository;
        this.proveedorRepository = proveedorRepository;
        this.almacenesRepository = almacenesRepository;
        this.configuracionService = configuracionService;
    }

    /** Consumo de un producto en el periodo analizado. */
    private record Consumo(double total, double sumaCuadrados) {
        double promedioDiario(int dias) {
            return dias <= 0 ? 0 : total / dias;
        }

        /** Que tan irregular es el consumo; los dias sin movimiento tambien cuentan. */
        double desviacion(int dias) {
            if (dias <= 1) return 0;
            double media = promedioDiario(dias);
            double varianza = (sumaCuadrados - dias * media * media) / (dias - 1);
            return varianza <= 0 ? 0 : Math.sqrt(varianza);
        }
    }

    @Transactional(readOnly = true)
    public SugerenciaCompraDto generar(Long almacenId) {
        Almacenes almacen = almacenesRepository.findById(almacenId)
                .orElseThrow(() -> new IllegalStateException("El almacen indicado no existe."));

        int diasHistorial = Math.max(configuracionService.entero(ConfiguracionService.COMPRAS_DIAS_HISTORIAL, 56), 7);
        int diasCoberturaGeneral = Math.max(configuracionService.entero(ConfiguracionService.COMPRAS_DIAS_COBERTURA, 7), 1);
        int diasEntregaDefecto = Math.max(configuracionService.entero(ConfiguracionService.COMPRAS_DIAS_ENTREGA, 2), 0);
        double factorSeguridad = configuracionService.decimal(ConfiguracionService.COMPRAS_FACTOR_SEGURIDAD,
                new BigDecimal("1.65")).doubleValue();

        Map<Long, Consumo> consumos = consumoPorProducto(almacenId, diasHistorial);
        Map<Long, BigDecimal> enCamino = pendientePorProducto(almacenId);
        Map<Long, Proveedor> proveedores = new HashMap<>();
        proveedorRepository.findAll().forEach(p -> proveedores.put(p.getId(), p));

        List<String> avisos = new ArrayList<>();
        Map<String, List<SugerenciaCompraDto.Linea>> porProveedor = new LinkedHashMap<>();
        Map<String, Proveedor> datosProveedor = new HashMap<>();
        int revisados = 0;

        for (Stock fila : stockRepository.findByAlmacenesId(almacenId)) {
            Producto producto = fila.getProducto();
            if (producto == null || Boolean.FALSE.equals(producto.getActivo())) continue;
            revisados++;

            BigDecimal stockActual = fila.getCantidad() == null ? BigDecimal.ZERO : fila.getCantidad();
            BigDecimal pendiente = enCamino.getOrDefault(producto.getId(), BigDecimal.ZERO);
            BigDecimal disponible = stockActual.add(pendiente);

            ProveedorProducto acuerdo = mejorAcuerdo(producto.getId());
            Proveedor proveedor = proveedorDe(fila, acuerdo, proveedores);
            int diasEntrega = diasEntrega(acuerdo, proveedor, diasEntregaDefecto);

            Consumo consumo = consumos.get(producto.getId());
            double consumoDiario = consumo == null ? 0 : consumo.promedioDiario(diasHistorial);
            double seguridad = consumo == null ? 0
                    : factorSeguridad * consumo.desviacion(diasHistorial) * Math.sqrt(Math.max(diasEntrega, 1));

            boolean manual = Boolean.FALSE.equals(fila.getPoliticaAutomatica());
            int diasCobertura = fila.getDiasCobertura() != null && fila.getDiasCobertura() > 0
                    ? fila.getDiasCobertura() : diasCoberturaGeneral;

            BigDecimal punto;
            BigDecimal objetivo;
            String detalleCalculo;

            if (manual && fila.getStockMaximo() != null) {
                punto = fila.getStockMinimo() != null ? fila.getStockMinimo() : minimoDelProducto(producto);
                objetivo = fila.getStockMaximo();
                detalleCalculo = "mínimo y máximo fijados a mano (" + texto(punto) + " / " + texto(objetivo) + ")";
            } else if (consumoDiario > 0) {
                punto = decimal(consumoDiario * diasEntrega + seguridad);
                objetivo = decimal(consumoDiario * (diasEntrega + diasCobertura) + seguridad);
                detalleCalculo = "consume " + texto(decimal(consumoDiario)) + " " + unidad(producto) + "/día"
                        + " · el proveedor demora " + diasEntrega + " día(s)"
                        + " · cobertura de " + diasCobertura + " día(s)";
            } else {
                // Sin historial todavia: se cae al stock minimo del producto
                punto = minimoDelProducto(producto);
                objetivo = punto.multiply(BigDecimal.valueOf(2));
                detalleCalculo = "sin consumo registrado en los últimos " + diasHistorial + " días; se usa el stock mínimo";
            }

            if (disponible.compareTo(punto) > 0 || objetivo.signum() <= 0) continue;

            BigDecimal cantidad = objetivo.subtract(disponible).setScale(ESCALA, RoundingMode.HALF_UP);
            if (cantidad.signum() <= 0) continue;

            List<String> notas = new ArrayList<>();

            // No comprar mas de lo que alcanza a consumirse antes de vencer
            if (producto.getVidaUtilDias() != null && producto.getVidaUtilDias() > 0 && consumoDiario > 0) {
                BigDecimal tope = decimal(consumoDiario * producto.getVidaUtilDias());
                if (tope.signum() > 0 && cantidad.compareTo(tope) > 0) {
                    cantidad = tope;
                    notas.add("ajustado a su vida útil de " + producto.getVidaUtilDias() + " días");
                }
            }

            // Redondeo a la presentacion de compra (caja, saco, paquete)
            BigDecimal multiplo = producto.getMultiploCompra();
            if (multiplo != null && multiplo.signum() > 0) {
                BigDecimal veces = cantidad.divide(multiplo, 0, RoundingMode.CEILING);
                cantidad = veces.multiply(multiplo).setScale(ESCALA, RoundingMode.HALF_UP);
                notas.add("redondeado a presentaciones de " + texto(multiplo));
            }

            BigDecimal precio = precioDe(acuerdo, producto);
            String claveProveedor = proveedor != null ? proveedor.getNombre() : SIN_PROVEEDOR;
            if (proveedor == null) {
                notas.add("sin proveedor asignado");
            } else {
                datosProveedor.put(claveProveedor, proveedor);
            }

            Integer diasRestantes = consumoDiario > 0
                    ? (int) Math.floor(stockActual.doubleValue() / consumoDiario) : null;

            String justificacion = "Quedan " + texto(stockActual) + " " + unidad(producto)
                    + (pendiente.signum() > 0 ? " (+" + texto(pendiente) + " en camino)" : "")
                    + (diasRestantes != null ? " para " + diasRestantes + " día(s)" : "")
                    + " · " + detalleCalculo;

            porProveedor.computeIfAbsent(claveProveedor, k -> new ArrayList<>())
                    .add(new SugerenciaCompraDto.Linea(
                            producto.getId(), producto.getNombre(), unidad(producto),
                            stockActual, pendiente, decimal(consumoDiario), punto, objetivo,
                            cantidad, precio, cantidad.multiply(precio).setScale(2, RoundingMode.HALF_UP),
                            diasRestantes, manual, justificacion,
                            notas.isEmpty() ? null : String.join(" · ", notas)));
        }

        List<SugerenciaCompraDto.GrupoProveedor> grupos = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        int lineas = 0;

        for (Map.Entry<String, List<SugerenciaCompraDto.Linea>> entrada : porProveedor.entrySet()) {
            List<SugerenciaCompraDto.Linea> items = new ArrayList<>(entrada.getValue());
            items.sort(Comparator.comparing(l -> l.diasRestantes() == null ? Integer.MAX_VALUE : l.diasRestantes()));

            BigDecimal totalGrupo = items.stream()
                    .map(SugerenciaCompraDto.Linea::importe)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            Proveedor proveedor = datosProveedor.get(entrada.getKey());
            BigDecimal minimo = proveedor == null ? null : proveedor.getMontoMinimoPedido();
            boolean alcanza = minimo == null || minimo.signum() <= 0 || totalGrupo.compareTo(minimo) >= 0;
            if (!alcanza) {
                avisos.add(entrada.getKey() + ": el pedido suma " + texto(totalGrupo)
                        + " y su compra mínima es " + texto(minimo) + ".");
            }
            if (proveedor == null) {
                avisos.add(items.size() + " producto(s) no tienen proveedor asignado: asígnalo en Proveedores"
                        + " para que la próxima sugerencia los agrupe.");
            }

            grupos.add(new SugerenciaCompraDto.GrupoProveedor(
                    proveedor == null ? null : proveedor.getId(), entrada.getKey(),
                    totalGrupo, minimo, alcanza, items));
            total = total.add(totalGrupo);
            lineas += items.size();
        }

        grupos.sort(Comparator.comparing((SugerenciaCompraDto.GrupoProveedor g) -> SIN_PROVEEDOR.equals(g.proveedorNombre()))
                .thenComparing(SugerenciaCompraDto.GrupoProveedor::proveedorNombre));

        if (lineas == 0) {
            avisos.add("Ningún producto llegó a su punto de reposición: no hace falta comprar todavía.");
        }

        return new SugerenciaCompraDto(almacen.getId(), almacen.getNombre(), LocalDateTime.now(),
                diasCoberturaGeneral, diasHistorial, revisados, lineas,
                total.setScale(2, RoundingMode.HALF_UP), grupos, avisos);
    }

    /** Cuantos productos de un almacen estan en o por debajo de su punto de reposicion. */
    @Transactional(readOnly = true)
    public int contarPorReponer(Long almacenId) {
        return generar(almacenId).lineas();
    }

    // ---------------- apoyo ----------------

    private Map<Long, Consumo> consumoPorProducto(Long almacenId, int dias) {
        Map<Long, Consumo> consumos = new HashMap<>();
        LocalDateTime desde = LocalDateTime.now().minusDays(dias);

        for (Object[] fila : movimientoRepository.consumoDiarioPorProducto(almacenId, desde)) {
            Long productoId = ((Number) fila[0]).longValue();
            double cantidad = fila[2] == null ? 0 : ((Number) fila[2]).doubleValue();
            Consumo actual = consumos.getOrDefault(productoId, new Consumo(0, 0));
            consumos.put(productoId, new Consumo(actual.total() + cantidad,
                    actual.sumaCuadrados() + cantidad * cantidad));
        }
        return consumos;
    }

    private Map<Long, BigDecimal> pendientePorProducto(Long almacenId) {
        Map<Long, BigDecimal> pendientes = new HashMap<>();
        for (Object[] fila : detalleOrdenRepository.cantidadesPendientesPorAlmacen(almacenId)) {
            if (fila[0] == null) continue;
            pendientes.put(((Number) fila[0]).longValue(),
                    fila[1] == null ? BigDecimal.ZERO : (BigDecimal) fila[1]);
        }
        return pendientes;
    }

    /** El proveedor preferido del producto; si no hay, el mas barato de los registrados. */
    private ProveedorProducto mejorAcuerdo(Long productoId) {
        List<ProveedorProducto> acuerdos = proveedorProductoRepository.findByProductoIdAndActivoTrue(productoId);
        if (acuerdos.isEmpty()) return null;

        Optional<ProveedorProducto> preferido = acuerdos.stream()
                .filter(a -> Boolean.TRUE.equals(a.getPreferido()))
                .findFirst();
        if (preferido.isPresent()) return preferido.get();

        return acuerdos.stream()
                .filter(a -> a.getPrecioReferencial() != null)
                .min(Comparator.comparing(ProveedorProducto::getPrecioReferencial))
                .orElse(acuerdos.get(0));
    }

    private Proveedor proveedorDe(Stock fila, ProveedorProducto acuerdo, Map<Long, Proveedor> proveedores) {
        if (acuerdo != null && proveedores.containsKey(acuerdo.getProveedorId())) {
            return proveedores.get(acuerdo.getProveedorId());
        }
        return fila.getProveedor();
    }

    private int diasEntrega(ProveedorProducto acuerdo, Proveedor proveedor, int porDefecto) {
        if (acuerdo != null && acuerdo.getTiempoEntregaDias() != null && acuerdo.getTiempoEntregaDias() > 0) {
            return acuerdo.getTiempoEntregaDias();
        }
        if (proveedor != null && proveedor.getDiasEntrega() != null && proveedor.getDiasEntrega() > 0) {
            return proveedor.getDiasEntrega();
        }
        return porDefecto;
    }

    private BigDecimal precioDe(ProveedorProducto acuerdo, Producto producto) {
        if (acuerdo != null && acuerdo.getPrecioReferencial() != null && acuerdo.getPrecioReferencial().signum() > 0) {
            return acuerdo.getPrecioReferencial();
        }
        return producto.getPrecioActual() == null ? BigDecimal.ZERO : producto.getPrecioActual();
    }

    private BigDecimal minimoDelProducto(Producto producto) {
        return producto.getStockMinimo() == null ? BigDecimal.ZERO : producto.getStockMinimo();
    }

    private String unidad(Producto producto) {
        return producto.getUnidadMedida() == null ? "" : producto.getUnidadMedida();
    }

    private BigDecimal decimal(double valor) {
        return BigDecimal.valueOf(valor).setScale(ESCALA, RoundingMode.HALF_UP);
    }

    private String texto(BigDecimal valor) {
        return valor == null ? "-" : valor.stripTrailingZeros().toPlainString();
    }
}
