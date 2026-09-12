package com.loloyta.repository;

import com.loloyta.model.ProductoPrecioHistorial;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ProductoPrecioHistorialRepository extends JpaRepository<ProductoPrecioHistorial, Long> {
    List<ProductoPrecioHistorial> findByProductoIdOrderByFechaDesc(Long productoId);
}
