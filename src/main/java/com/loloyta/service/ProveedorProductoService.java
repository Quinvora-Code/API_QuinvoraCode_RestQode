package com.loloyta.service;

import com.loloyta.model.DetalleOrdenCompra;
import com.loloyta.model.Movimiento;
import com.loloyta.model.Producto;
import com.loloyta.model.Proveedor;
import com.loloyta.model.Stock;
import com.loloyta.repository.DetalleOrdenCompraRepository;
import com.loloyta.repository.MovimientoRepository;
import com.loloyta.repository.StockRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Lo que cada proveedor surte hoy, leido del historico de compras.
 *
 * No es una configuracion aparte: quien define el proveedor de un producto es
 * Auditoria de Stock, y quien lo confirma es la orden de compra. Aqui solo se
 * consulta el resultado.
 */
@Service
public class ProveedorProductoService {

    private final MovimientoRepository movimientoRepository;
    private final DetalleOrdenCompraRepository detalleOrdenCompraRepository;
    private final StockRepository stockRepository;

    public ProveedorProductoService(MovimientoRepository movimientoRepository,
                                    DetalleOrdenCompraRepository detalleOrdenCompraRepository,
                                    StockRepository stockRepository) {
        this.movimientoRepository = movimientoRepository;
        this.detalleOrdenCompraRepository = detalleOrdenCompraRepository;
        this.stockRepository = stockRepository;
    }

    /**
     * Un producto aparece en la lista de un proveedor cuando su ultima compra en
     * ese almacen se le hizo a el. La fila avisa si el proveedor asignado hoy en
     * Auditoria ya no es el de esa ultima compra.
     *
     * @param almacenId null trae todos los almacenes
     */
    @Transactional(readOnly = true)
    public List<Map<String, Object>> listarComprasPorProveedor(Long proveedorId, Long almacenId) {
        List<Movimiento> compras = movimientoRepository.findUltimasComprasPorProveedor(proveedorId, almacenId);

        return compras.stream().map(m -> {
            Producto producto = m.getProducto();
            Proveedor asignado = producto == null || m.getAlmacen() == null ? null
                    : stockRepository.findByAlmacenesIdAndProductoId(m.getAlmacen().getId(), producto.getId())
                        .map(Stock::getProveedor).orElse(null);

            Map<String, Object> fila = new LinkedHashMap<>();
            fila.put("productoId", producto != null ? producto.getId() : null);
            fila.put("productoNombre", producto != null ? producto.getNombre() : "(producto eliminado)");
            fila.put("unidadMedida", producto != null ? producto.getUnidadMedida() : null);
            fila.put("almacenId", m.getAlmacen() != null ? m.getAlmacen().getId() : null);
            fila.put("almacenNombre", m.getAlmacen() != null ? m.getAlmacen().getNombre() : "-");
            fila.put("fecha", m.getFecha());
            fila.put("cantidad", m.getCantidad());
            fila.put("precioUnitario", precioDeLaCompra(m, producto));
            fila.put("ordenId", m.getOrdenCompra() != null ? m.getOrdenCompra().getId() : null);
            fila.put("proveedorAsignadoNombre", asignado != null ? asignado.getNombre() : null);
            fila.put("asignadoCoincide", asignado != null && asignado.getId().equals(proveedorId));
            return fila;
        }).toList();
    }

    /** El precio que se pago en esa compra, no el precio que tiene hoy el producto. */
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
