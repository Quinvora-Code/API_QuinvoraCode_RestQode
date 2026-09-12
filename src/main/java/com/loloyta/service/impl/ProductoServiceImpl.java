package com.loloyta.service.impl;

import com.loloyta.model.Producto;
import com.loloyta.repository.ProductoRepository;
import com.loloyta.service.ProductoService;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
public class ProductoServiceImpl implements ProductoService {

    @org.springframework.beans.factory.annotation.Autowired
    private com.loloyta.service.UnidadMedidaService unidadMedidaService;

    @org.springframework.beans.factory.annotation.Autowired
    private com.loloyta.service.PrecioHistorialService precioHistorialService;

    private final ProductoRepository productoRepository;

    public ProductoServiceImpl(ProductoRepository productoRepository) {
        this.productoRepository = productoRepository;
    }

    @Override
    public List<Producto> listar() {
        return productoRepository.findAll();
    }

    @Override
    public Producto guardar(Producto producto) {
        String nombre = producto.getNombre().trim();

        if (productoRepository.existsByNombreIgnoreCase(nombre)) {
            throw new RuntimeException("Ya existe un producto con ese nombre.");
        }

        producto.setNombre(nombre);
        producto.setUnidad(resolverUnidad(producto));

        if (producto.getDescripcion() != null) {
            producto.setDescripcion(producto.getDescripcion().trim());
        }

        if (producto.getUnidadMedida() != null) {
            producto.setUnidadMedida(producto.getUnidadMedida().trim());
        }

        Producto guardado = productoRepository.save(producto);
        precioHistorialService.registrar(guardado.getId(), null, guardado.getPrecioActual(),
                com.loloyta.model.enums.OrigenPrecio.MANUAL, null);
        return guardado;
    }

    /** La unidad llega como codigo (KG, LTS...) desde el formulario o como objeto con id. */
    private com.loloyta.model.UnidadMedida resolverUnidad(Producto datos) {
        if (datos.getUnidad() != null && datos.getUnidad().getId() != null) {
            return unidadMedidaService.obtener(datos.getUnidad().getId());
        }
        return unidadMedidaService.porCodigo(datos.getUnidadMedida());
    }

    @Override
    public Producto buscarPorId(Long id) {
        return productoRepository.findById(id).orElse(null);
    }


    @Override
    public Producto actualizar(Long id, Producto producto) {
        Producto p = productoRepository.findById(id).orElse(null);

        if (p != null) {
            String nombre = producto.getNombre().trim();

            if (productoRepository.existsByNombreIgnoreCaseAndIdNot(nombre, id)) {
                throw new RuntimeException("Ya existe un producto con ese nombre.");
            }

            p.setNombre(nombre);
            p.setDescripcion(producto.getDescripcion() != null ? producto.getDescripcion().trim() : null);
            p.setCategoria(producto.getCategoria());
            p.setUnidad(resolverUnidad(producto));
            java.math.BigDecimal precioAnterior = p.getPrecioActual();
            p.setPrecioActual(producto.getPrecioActual());
            p.setStockMinimo(producto.getStockMinimo());
            p.setActivo(producto.getActivo());

            Producto actualizado = productoRepository.save(p);
            precioHistorialService.registrar(actualizado.getId(), precioAnterior, actualizado.getPrecioActual(),
                    com.loloyta.model.enums.OrigenPrecio.MANUAL, null);
            return actualizado;
        }

        return null;
    }

    @Override
    public void eliminar(Long id) {
        Producto p = productoRepository.findById(id).orElse(null);

        if (p != null) {
            p.setActivo(false);
            productoRepository.save(p);
        }
    }
    
    @Override
    public Producto toggleActivo(Long id) {
        Producto p = productoRepository.findById(id).orElse(null);

        if (p != null) {
            p.setActivo(!Boolean.TRUE.equals(p.getActivo()));
            return productoRepository.save(p);
        }

        return null;
    }

    @Override
    public Map<String, Object> buscarDuplicadoPorNombre(String nombre, Long idActual) {
        String limpio = (nombre == null) ? "" : nombre.trim();
        if (limpio.isEmpty()) {
            return Map.of("duplicado", false);
        }

        boolean duplicado = (idActual == null)
                ? productoRepository.existsByNombreIgnoreCase(limpio)
                : productoRepository.existsByNombreIgnoreCaseAndIdNot(limpio, idActual);

        return Map.of("duplicado", duplicado);
    }
}
