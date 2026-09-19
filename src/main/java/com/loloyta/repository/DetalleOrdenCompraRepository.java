package com.loloyta.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;

import com.loloyta.model.DetalleOrdenCompra;

public interface DetalleOrdenCompraRepository extends JpaRepository<DetalleOrdenCompra, Long> {

    List<DetalleOrdenCompra> findByOrdenCompraId(Long ordenId);

    @Transactional
    long deleteByOrdenCompraId(Long ordenId);

    /** Lo que ya esta pedido y aun no llega a un almacen, por producto. */
    @org.springframework.data.jpa.repository.Query(
            "SELECT d.producto.id, SUM(d.cantidad) FROM DetalleOrdenCompra d " +
            "WHERE d.ordenCompra.almacenes.id = :almacenId " +
            "AND d.ordenCompra.estado = com.loloyta.model.enums.EstadoDocumento.PENDIENTE " +
            "GROUP BY d.producto.id")
    List<Object[]> cantidadesPendientesPorAlmacen(
            @org.springframework.data.repository.query.Param("almacenId") Long almacenId);
}