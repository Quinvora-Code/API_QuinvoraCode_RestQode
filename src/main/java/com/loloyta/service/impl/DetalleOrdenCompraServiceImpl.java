package com.loloyta.service.impl;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.loloyta.model.DetalleOrdenCompra;
import com.loloyta.model.Proveedor;
import com.loloyta.repository.DetalleOrdenCompraRepository;
import com.loloyta.repository.ProveedorRepository;
import com.loloyta.service.DetalleOrdenCompraService;

@Service
public class DetalleOrdenCompraServiceImpl implements DetalleOrdenCompraService {

    @Autowired
    private DetalleOrdenCompraRepository repository;

    @Autowired
    private ProveedorRepository proveedorRepository;

    @Override
    public List<DetalleOrdenCompra> listar() {
        return repository.findAll();
    }

    @Override
    public List<DetalleOrdenCompra> listarPorOrden(Long ordenId) {
        return repository.findByOrdenCompraId(ordenId);
    }

    @Override
    public DetalleOrdenCompra crear(DetalleOrdenCompra detalle) {
        BigDecimal importe = detalle.getPrecioUnitario().multiply(detalle.getCantidad());
        detalle.setImporteTotal(importe);
        detalle.setProveedor(resolverProveedor(detalle.getProveedor()));
        return repository.save(detalle);
    }

    @Override
    public DetalleOrdenCompra actualizar(Long id, DetalleOrdenCompra detalleActualizado) {
        DetalleOrdenCompra detalle = repository.findById(id)
                .orElseThrow(() -> new RuntimeException("Detalle no encontrado"));

        detalle.setProducto(detalleActualizado.getProducto());
        detalle.setCantidad(detalleActualizado.getCantidad());
        detalle.setPrecioUnitario(detalleActualizado.getPrecioUnitario());
        detalle.setMetodoPago(detalleActualizado.getMetodoPago());
        detalle.setProveedor(resolverProveedor(detalleActualizado.getProveedor()));

        BigDecimal importe = detalle.getPrecioUnitario().multiply(detalle.getCantidad());
        detalle.setImporteTotal(importe);

        return repository.save(detalle);
    }

    /** El front manda solo el id; aqui se trae el proveedor completo o se deja vacio. */
    private Proveedor resolverProveedor(Proveedor recibido) {
        if (recibido == null || recibido.getId() == null) {
            return null;
        }
        return proveedorRepository.findById(recibido.getId())
                .orElseThrow(() -> new RuntimeException("Proveedor no encontrado"));
    }

    @Override
    public void eliminar(Long id) {
        repository.deleteById(id);
    }

    @Override
    @Transactional
    public void eliminarPorOrdenId(Long ordenId) {
        repository.deleteByOrdenCompraId(ordenId);
    }
}