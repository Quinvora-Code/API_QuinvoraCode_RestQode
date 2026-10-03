package com.loloyta.service.impl;

import com.loloyta.model.enums.TipoMovimiento;

import com.loloyta.model.enums.EstadoDocumento;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.loloyta.model.DetalleOrdenCompra;
import com.loloyta.model.Movimiento;
import com.loloyta.model.OrdenCompra;
import com.loloyta.model.Producto;
import com.loloyta.model.Stock;
import com.loloyta.repository.DetalleOrdenCompraRepository;
import com.loloyta.repository.MovimientoRepository;
import com.loloyta.repository.OrdenCompraRepository;
import com.loloyta.repository.StockRepository;
import com.loloyta.service.AuthService;
import com.loloyta.service.OrdenCompraService;
import com.loloyta.service.StockLoteService;
import com.loloyta.repository.ProductoRepository;

@Service
public class OrdenCompraServiceImpl implements OrdenCompraService {

    @org.springframework.beans.factory.annotation.Autowired
    private com.loloyta.service.PrecioHistorialService precioHistorialService;

    @org.springframework.beans.factory.annotation.Autowired
    private com.loloyta.repository.ProveedorRepository proveedorRepository;
	
	@Autowired
	private AuthService authService;

    @Autowired
    private OrdenCompraRepository ordenCompraRepository;

    @Autowired
    private ProductoRepository productoRepository;

    @Autowired
    private DetalleOrdenCompraRepository detalleRepository;

    @Autowired
    private StockRepository stockRepository;

    @Autowired
    private MovimientoRepository movimientoRepository;
    
    @Autowired
    private StockLoteService stockLoteService;

    @Override
    public List<OrdenCompra> listar() {
        return ordenCompraRepository.findAll();
    }

    @Override
    public Optional<OrdenCompra> obtenerPorId(Long id) {
        return ordenCompraRepository.findById(id);
    }

    @Override
    public OrdenCompra crear(OrdenCompra orden) {
    	orden.setUsuario(authService.obtenerUsuarioAutenticado());
        orden.setEstado(EstadoDocumento.PENDIENTE);
        if (orden.getFecha() == null) {
            orden.setFecha(LocalDateTime.now());
        }
        if (orden.getMontoTotal() == null) {
            orden.setMontoTotal(BigDecimal.ZERO);
        }
        return ordenCompraRepository.save(orden);
    }

    @Override
    public OrdenCompra actualizar(Long id, OrdenCompra ordenActualizada) {
        OrdenCompra orden = ordenCompraRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Orden no encontrada"));

        if (orden.getEstado() != EstadoDocumento.PENDIENTE) {
            throw new RuntimeException("Solo se puede editar una orden en estado PENDIENTE");
        }

        orden.setAlmacenes(ordenActualizada.getAlmacenes());
        orden.setProveedor(ordenActualizada.getProveedor() != null && ordenActualizada.getProveedor().getId() != null
                ? proveedorRepository.findById(ordenActualizada.getProveedor().getId())
                        .orElseThrow(() -> new RuntimeException("Proveedor no encontrado"))
                : null);
        //orden.setUsuario(ordenActualizada.getUsuario());

        return ordenCompraRepository.save(orden);
    }

    @Override
    @Transactional
    public OrdenCompra cambiarEstado(Long id, String estado) {
        OrdenCompra orden = ordenCompraRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Orden no encontrada"));

        if (orden.getEstado() == EstadoDocumento.CONFIRMADA) {
            return orden;
        }

        EstadoDocumento nuevoEstado;
        try {
            nuevoEstado = EstadoDocumento.valueOf(estado.trim().toUpperCase());
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new RuntimeException("Estado de orden no valido: " + estado);
        }

        if (nuevoEstado != EstadoDocumento.CONFIRMADA) {
            orden.setEstado(nuevoEstado);
            return ordenCompraRepository.save(orden);
        }

        List<DetalleOrdenCompra> detalles = detalleRepository.findByOrdenCompraId(id);

        if (detalles.isEmpty()) {
            throw new RuntimeException("La orden no tiene productos para confirmar");
        }

        BigDecimal total = BigDecimal.ZERO;

        for (DetalleOrdenCompra d : detalles) {
            BigDecimal cantidad = d.getCantidad() != null ? d.getCantidad() : BigDecimal.ZERO;
            BigDecimal precio = d.getPrecioUnitario() != null ? d.getPrecioUnitario() : BigDecimal.ZERO;

            if (cantidad.compareTo(BigDecimal.ZERO) <= 0) {
                throw new RuntimeException("La cantidad debe ser mayor a cero");
            }

            if (precio.compareTo(BigDecimal.ZERO) < 0) {
                throw new RuntimeException("El precio no puede ser negativo");
            }

            BigDecimal importe = cantidad.multiply(precio);
            d.setImporteTotal(importe);
            detalleRepository.save(d);

            total = total.add(importe);
        }

        orden.setMontoTotal(total);
        orden.setEstado(EstadoDocumento.CONFIRMADA);

        for (DetalleOrdenCompra d : detalles) {
            Producto producto = d.getProducto();

            // El proveedor de la linea manda; si esa linea no trae ninguno se
            // usa el de la cabecera, que es lo unico que habia antes.
            com.loloyta.model.Proveedor proveedorCompra =
                    d.getProveedor() != null ? d.getProveedor() : orden.getProveedor();

            if (producto != null && d.getPrecioUnitario() != null) {
                java.math.BigDecimal precioAnterior = producto.getPrecioActual();
                producto.setPrecioActual(d.getPrecioUnitario());
                productoRepository.save(producto);
                precioHistorialService.registrar(producto.getId(), precioAnterior, d.getPrecioUnitario(),
                        com.loloyta.model.enums.OrigenPrecio.ORDEN_COMPRA, orden.getId());
            }

            Stock stock = stockRepository
                    .findByAlmacenesIdAndProductoId(
                            orden.getAlmacenes().getId(),
                            d.getProducto().getId()
                    )
                    .orElse(null);

            if (stock == null) {
                stock = new Stock();
                stock.setAlmacenes(orden.getAlmacenes());
                stock.setProducto(d.getProducto());
                stock.setCantidad(BigDecimal.ZERO);
            }

            if (stock.getCantidad() == null) {
                stock.setCantidad(BigDecimal.ZERO);
            }

            // A quien le compramos hoy pasa a ser el proveedor del producto en
            // este almacen, que es lo que muestra Auditoria de Stock.
            if (proveedorCompra != null) {
                stock.setProveedor(proveedorCompra);
            }

            stock.setCantidad(stock.getCantidad().add(d.getCantidad()));
            stock.setUltimaActualizacion(LocalDateTime.now());
            stockRepository.save(stock);
            
            // La linea recuerda su lote: es lo que permite anular sin adivinar
            d.setLote(stockLoteService.crearLote(
                    d.getProducto().getId(),
                    orden.getAlmacenes().getId(),
                    d.getCantidad(),
                    d.getPrecioUnitario()
            ));
            detalleRepository.save(d);

            Movimiento mov = new Movimiento();
            mov.setUsuario(authService.obtenerUsuarioAutenticado());
            mov.setTipo(TipoMovimiento.INGRESO);
            mov.setOrdenCompra(orden);
            mov.setCantidad(d.getCantidad());
            mov.setFecha(LocalDateTime.now());
            mov.setUsuario(authService.obtenerUsuarioAutenticado());
            mov.setAlmacen(orden.getAlmacenes());
            mov.setProducto(d.getProducto());
            mov.setProveedor(proveedorCompra);
            mov.setPrecioUnitario(d.getPrecioUnitario());

            movimientoRepository.save(mov);
        }

        return ordenCompraRepository.save(orden);
    }

    @Override
    @Transactional
    public void eliminar(Long id) {
        OrdenCompra orden = ordenCompraRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Orden no encontrada"));

        if (orden.getEstado() != EstadoDocumento.PENDIENTE) {
            throw new RuntimeException("Solo se puede eliminar una orden en estado PENDIENTE");
        }

        detalleRepository.deleteByOrdenCompraId(id);
        ordenCompraRepository.deleteById(id);
    }
}