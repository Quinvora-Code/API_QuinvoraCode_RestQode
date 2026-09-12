package com.loloyta.service;

import com.loloyta.model.Producto;
import com.loloyta.model.ProveedorProducto;
import com.loloyta.repository.ProductoRepository;
import com.loloyta.repository.ProveedorProductoRepository;
import com.loloyta.repository.ProveedorRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class ProveedorProductoService {

    private final ProveedorProductoRepository repository;
    private final ProductoRepository productoRepository;
    private final ProveedorRepository proveedorRepository;

    public ProveedorProductoService(ProveedorProductoRepository repository,
                                    ProductoRepository productoRepository,
                                    ProveedorRepository proveedorRepository) {
        this.repository = repository;
        this.productoRepository = productoRepository;
        this.proveedorRepository = proveedorRepository;
    }

    /** Catalogo de un proveedor con el nombre y precio vigente de cada producto. */
    @Transactional(readOnly = true)
    public List<Map<String, Object>> listarPorProveedor(Long proveedorId) {
        return repository.findByProveedorIdOrderByIdAsc(proveedorId).stream().map(pp -> {
            Producto producto = productoRepository.findById(pp.getProductoId()).orElse(null);

            Map<String, Object> fila = new LinkedHashMap<>();
            fila.put("id", pp.getId());
            fila.put("proveedorId", pp.getProveedorId());
            fila.put("productoId", pp.getProductoId());
            fila.put("productoNombre", producto != null ? producto.getNombre() : "(producto eliminado)");
            fila.put("unidadMedida", producto != null ? producto.getUnidadMedida() : null);
            fila.put("precioActual", producto != null ? producto.getPrecioActual() : null);
            fila.put("precioReferencial", pp.getPrecioReferencial());
            fila.put("tiempoEntregaDias", pp.getTiempoEntregaDias());
            fila.put("codigoProveedor", pp.getCodigoProveedor());
            fila.put("preferido", pp.getPreferido());
            fila.put("activo", pp.getActivo());
            return fila;
        }).toList();
    }

    @Transactional
    public ProveedorProducto guardar(Long proveedorId, Long id, Long productoId, BigDecimal precioReferencial,
                                     Integer tiempoEntregaDias, String codigoProveedor, Boolean preferido, Boolean activo) {
        proveedorRepository.findById(proveedorId)
                .orElseThrow(() -> new IllegalStateException("El proveedor no existe."));
        if (productoId == null || !productoRepository.existsById(productoId)) {
            throw new IllegalStateException("Selecciona un producto valido.");
        }
        if (precioReferencial != null && precioReferencial.signum() < 0) {
            throw new IllegalStateException("El precio no puede ser negativo.");
        }

        ProveedorProducto registro;
        if (id != null) {
            registro = repository.findById(id).orElseThrow(() -> new IllegalStateException("El registro no existe."));
        } else {
            repository.findByProveedorIdAndProductoId(proveedorId, productoId).ifPresent(existente -> {
                throw new IllegalStateException("Ese producto ya esta asociado a este proveedor.");
            });
            registro = new ProveedorProducto();
            registro.setProveedorId(proveedorId);
        }

        registro.setProductoId(productoId);
        registro.setPrecioReferencial(precioReferencial);
        registro.setTiempoEntregaDias(tiempoEntregaDias);
        registro.setCodigoProveedor(codigoProveedor == null ? null : codigoProveedor.trim());
        registro.setPreferido(Boolean.TRUE.equals(preferido));
        registro.setActivo(activo == null || activo);
        return repository.save(registro);
    }

    @Transactional
    public void eliminar(Long id) {
        repository.deleteById(id);
    }
}
