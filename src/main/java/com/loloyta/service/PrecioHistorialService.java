package com.loloyta.service;

import com.loloyta.model.ProductoPrecioHistorial;
import com.loloyta.model.enums.OrigenPrecio;
import com.loloyta.repository.ProductoPrecioHistorialRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class PrecioHistorialService {

    private final ProductoPrecioHistorialRepository repository;

    public PrecioHistorialService(ProductoPrecioHistorialRepository repository) {
        this.repository = repository;
    }

    /** Registra el cambio solo si el precio realmente vario. */
    @Transactional
    public void registrar(Long productoId, BigDecimal anterior, BigDecimal nuevo, OrigenPrecio origen, Long referenciaId) {
        if (productoId == null || nuevo == null) return;
        if (anterior != null && anterior.compareTo(nuevo) == 0) return;

        ProductoPrecioHistorial registro = new ProductoPrecioHistorial();
        registro.setProductoId(productoId);
        registro.setPrecioAnterior(anterior);
        registro.setPrecioNuevo(nuevo);
        registro.setOrigen(origen);
        registro.setReferenciaId(referenciaId);
        registro.setFecha(LocalDateTime.now());
        repository.save(registro);
    }

    public List<ProductoPrecioHistorial> listar(Long productoId) {
        return repository.findByProductoIdOrderByFechaDesc(productoId);
    }
}
