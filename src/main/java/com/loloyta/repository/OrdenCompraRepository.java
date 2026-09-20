package com.loloyta.repository;

import com.loloyta.model.enums.EstadoDocumento;

import org.springframework.data.jpa.repository.JpaRepository;
import com.loloyta.model.OrdenCompra;

import java.util.Optional;

public interface OrdenCompraRepository extends JpaRepository<OrdenCompra, Long> {


    Optional<OrdenCompra> findFirstByAlmacenesIdAndUsuarioIdAndEstadoOrderByIdDesc(Long almacenId, Long usuarioId, EstadoDocumento estado);
    Optional<OrdenCompra> findFirstByAlmacenesIdAndEstadoOrderByIdDesc(Long almacenId, EstadoDocumento estado);

    long countByEstado(EstadoDocumento estado);

    java.util.List<OrdenCompra> findByEstadoOrderByFechaAsc(EstadoDocumento estado);

}