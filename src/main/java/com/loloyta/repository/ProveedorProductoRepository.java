package com.loloyta.repository;

import com.loloyta.model.ProveedorProducto;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ProveedorProductoRepository extends JpaRepository<ProveedorProducto, Long> {
    List<ProveedorProducto> findByProveedorIdOrderByIdAsc(Long proveedorId);
    List<ProveedorProducto> findByProductoIdAndActivoTrue(Long productoId);
    Optional<ProveedorProducto> findByProveedorIdAndProductoId(Long proveedorId, Long productoId);
}
