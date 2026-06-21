package com.loloyta.repository;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.loloyta.dto.ProductoGastoDto;
import com.loloyta.model.DetalleSalida;

public interface DetalleSalidaRepository extends JpaRepository<DetalleSalida, Long> {

    List<DetalleSalida> findBySalidaId(Long salidaId);
    
    void deleteBySalidaId(Long salidaId);

    @Query(value = "SELECT new com.loloyta.dto.ProductoGastoDto(p.id, p.nombre, a.id, a.nombre, p.precioActual, " +
            "SUM(CAST(d.cantidadDespacho AS java.math.BigDecimal) * CAST(p.precioActual AS java.math.BigDecimal)), " +
            "SUM(CAST(d.cantidadDespacho AS java.math.BigDecimal))) " +
            "FROM DetalleSalida d JOIN d.producto p JOIN d.salida s JOIN s.almacenes a " +
            "WHERE (:fechaDesde IS NULL OR s.fecha >= :fechaDesde) " +
            "AND (:fechaHasta IS NULL OR s.fecha <= :fechaHasta) " +
            "AND (:productoNombre IS NULL OR :productoNombre = '' OR LOWER(p.nombre) LIKE LOWER(CONCAT('%', :productoNombre, '%'))) " +
            "AND (:almacenId IS NULL OR a.id = :almacenId) " +
            "GROUP BY p.id, p.nombre, a.id, a.nombre, p.precioActual " +
            "ORDER BY SUM(CAST(d.cantidadDespacho AS java.math.BigDecimal) * CAST(p.precioActual AS java.math.BigDecimal)) DESC",
            countQuery = "SELECT COUNT(DISTINCT CONCAT(CAST(p.id AS string), '-', CAST(a.id AS string))) FROM DetalleSalida d JOIN d.producto p JOIN d.salida s JOIN s.almacenes a " +
                    "WHERE (:fechaDesde IS NULL OR s.fecha >= :fechaDesde) " +
                    "AND (:fechaHasta IS NULL OR s.fecha <= :fechaHasta) " +
                    "AND (:productoNombre IS NULL OR :productoNombre = '' OR LOWER(p.nombre) LIKE LOWER(CONCAT('%', :productoNombre, '%'))) " +
                    "AND (:almacenId IS NULL OR a.id = :almacenId)")
    Page<ProductoGastoDto> findGastosPorProducto(@Param("fechaDesde") LocalDateTime fechaDesde,
                                                 @Param("fechaHasta") LocalDateTime fechaHasta,
                                                 @Param("productoNombre") String productoNombre,
                                                 @Param("almacenId") Long almacenId,
                                                 Pageable pageable);
}