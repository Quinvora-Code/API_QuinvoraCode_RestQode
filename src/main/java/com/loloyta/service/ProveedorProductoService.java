package com.loloyta.service;

import com.loloyta.model.DetalleOrdenCompra;
import com.loloyta.model.Movimiento;
import com.loloyta.model.Producto;
import com.loloyta.model.Proveedor;
import com.loloyta.model.Stock;
import com.loloyta.repository.DetalleOrdenCompraRepository;
import com.loloyta.repository.MovimientoRepository;
import com.loloyta.repository.StockRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Lo que cada proveedor surte, tal como quedo configurado en Inventario Actual.
 *
 * Quien define el proveedor de un producto es Auditoria de Stock (o la propia
 * orden de compra al confirmarse). Aqui solo se consulta ese resultado, y a cada
 * fila se le agrega cuando fue la ultima vez que se le compro.
 */
@Service
public class ProveedorProductoService {

    private final StockRepository stockRepository;
    private final MovimientoRepository movimientoRepository;
    private final DetalleOrdenCompraRepository detalleOrdenCompraRepository;

    public ProveedorProductoService(StockRepository stockRepository,
                                    MovimientoRepository movimientoRepository,
                                    DetalleOrdenCompraRepository detalleOrdenCompraRepository) {
        this.stockRepository = stockRepository;
        this.movimientoRepository = movimientoRepository;
        this.detalleOrdenCompraRepository = detalleOrdenCompraRepository;
    }

    /**
     * Productos asignados a este proveedor, uno por almacen.
     *
     * @param almacenId null trae todos los almacenes
     */
    @Transactional(readOnly = true)
    public List<Map<String, Object>> listarPorProveedor(Long proveedorId, Long almacenId) {
        return stockRepository.findPorProveedor(proveedorId, almacenId).stream().map(fila -> {
            Producto producto = fila.getProducto();
            Movimiento ultima = ultimaCompra(producto, fila.getAlmacenes() == null ? null : fila.getAlmacenes().getId());

            Map<String, Object> datos = new LinkedHashMap<>();
            datos.put("productoId", producto == null ? null : producto.getId());
            datos.put("productoNombre", producto == null ? "(producto eliminado)" : producto.getNombre());
            datos.put("unidadMedida", producto == null ? null : producto.getUnidadMedida());
            datos.put("almacenId", fila.getAlmacenes() == null ? null : fila.getAlmacenes().getId());
            datos.put("almacenNombre", fila.getAlmacenes() == null ? "-" : fila.getAlmacenes().getNombre());
            datos.put("stockActual", fila.getCantidad());

            // La ultima compra puede no existir todavia, o haber sido a otro proveedor
            Proveedor compradoA = ultima == null ? null : ultima.getProveedor();
            datos.put("fechaUltimaCompra", ultima == null ? null : ultima.getFecha());
            datos.put("cantidadUltimaCompra", ultima == null ? null : ultima.getCantidad());
            datos.put("precioUltimaCompra", ultima == null ? null : precioDeLaCompra(ultima, producto));
            datos.put("ultimaCompraProveedorNombre", compradoA == null ? null : compradoA.getNombre());
            datos.put("ultimaCompraEsDeEste", compradoA != null && compradoA.getId().equals(proveedorId));
            return datos;
        }).toList();
    }

    private Movimiento ultimaCompra(Producto producto, Long almacenId) {
        if (producto == null || almacenId == null) return null;
        return movimientoRepository.findUltimaCompra(producto.getId(), almacenId, PageRequest.of(0, 1))
                .stream().findFirst().orElse(null);
    }

    /** El precio que se pago en esa compra, no el que tiene hoy el producto. */
    private BigDecimal precioDeLaCompra(Movimiento movimiento, Producto producto) {
        if (movimiento.getOrdenCompra() == null || producto == null) {
            return producto == null ? null : producto.getPrecioActual();
        }
        return detalleOrdenCompraRepository.findByOrdenCompraId(movimiento.getOrdenCompra().getId()).stream()
                .filter(d -> d.getProducto() != null && producto.getId().equals(d.getProducto().getId()))
                .map(DetalleOrdenCompra::getPrecioUnitario)
                .filter(p -> p != null)
                .findFirst()
                .orElse(producto.getPrecioActual());
    }
}
