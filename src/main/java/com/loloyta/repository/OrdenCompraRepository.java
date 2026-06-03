package com.loloyta.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import com.loloyta.model.OrdenCompra;

import java.util.Optional;

public interface OrdenCompraRepository extends JpaRepository<OrdenCompra, Long> {


    Optional<OrdenCompra> findFirstByAlmacenesIdAndUsuarioIdAndEstadoOrderByIdDesc(Long almacenId, Long usuarioId, String estado);
    Optional<OrdenCompra> findFirstByAlmacenesIdAndEstadoOrderByIdDesc(Long almacenId, String estado);

}