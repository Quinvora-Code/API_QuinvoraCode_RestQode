package com.loloyta.repository;

import com.loloyta.dto.MovimientoFlatDto;
import com.loloyta.model.Movimiento;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface MovimientoRepository extends JpaRepository<Movimiento, Long> {

    List<Movimiento> findByOrdenCompraId(Long ordenId);

    List<Movimiento> findBySalidaId(Long salidaId);

    List<Movimiento> findByMermaId(Long mermaId);

    List<Movimiento> findAllByOrderByFechaDesc();

    @Query("SELECT m.id FROM Movimiento m ORDER BY m.fecha DESC")
    List<Long> findTopMovimientoIds(Pageable pageable);

    @Query("SELECT m.id FROM Movimiento m " +
            "WHERE (CAST(:tipo AS string) IS NULL OR CAST(:tipo AS string) = '' OR UPPER(m.tipo) = UPPER(CAST(:tipo AS string))) " +
            "AND (m.fecha >= COALESCE(:fechaDesde, m.fecha)) " +
            "AND (m.fecha <= COALESCE(:fechaHasta, m.fecha)) " +
            "ORDER BY m.fecha DESC")
    List<Long> findIdsByFilters(@Param("tipo") String tipo,
                                @Param("fechaDesde") LocalDateTime fechaDesde,
                                @Param("fechaHasta") LocalDateTime fechaHasta,
                                Pageable pageable);

    @Query("SELECT COUNT(m) FROM Movimiento m " +
            "WHERE (CAST(:tipo AS string) IS NULL OR CAST(:tipo AS string) = '' OR UPPER(m.tipo) = UPPER(CAST(:tipo AS string))) " +
            "AND (m.fecha >= COALESCE(:fechaDesde, m.fecha)) " +
            "AND (m.fecha <= COALESCE(:fechaHasta, m.fecha))")
    long countByFilters(@Param("tipo") String tipo,
                        @Param("fechaDesde") LocalDateTime fechaDesde,
                        @Param("fechaHasta") LocalDateTime fechaHasta);

    @Query("SELECT new com.loloyta.dto.MovimientoFlatDto(" +
            "m.id, m.tipo, m.fecha, m.cantidad, p.precioActual, " +
            "u.nombre, u.apellido, u.username, oc.id, s.id, me.id) " +
            "FROM Movimiento m " +
            "LEFT JOIN m.producto p " +
            "LEFT JOIN m.usuario u " +
            "LEFT JOIN m.ordenCompra oc " +
            "LEFT JOIN m.salida s " +
            "LEFT JOIN m.merma me " +
            "WHERE m.id IN :ids " +
            "ORDER BY m.fecha DESC")
    List<MovimientoFlatDto> findFlatResumenByIds(@Param("ids") List<Long> ids);

    @Query("SELECT new com.loloyta.dto.ProductoGastoDto(p.id, p.nombre, a.id, a.nombre, p.precioActual, SUM(m.cantidad * p.precioActual), SUM(m.cantidad)) " +
            "FROM Movimiento m JOIN m.producto p JOIN m.almacen a " +
            "WHERE m.tipo = 'SALIDA' " +
            "AND (m.fecha >= COALESCE(:fechaDesde, m.fecha)) " +
            "AND (m.fecha <= COALESCE(:fechaHasta, m.fecha)) " +
            "AND (CAST(:productoNombre AS string) IS NULL OR CAST(:productoNombre AS string) = '' OR LOWER(p.nombre) LIKE LOWER(CONCAT('%', CAST(:productoNombre AS string), '%'))) " +
            "AND (a.id = COALESCE(:almacenId, a.id)) " +
            "GROUP BY p.id, p.nombre, a.id, a.nombre, p.precioActual " +
            "ORDER BY SUM(m.cantidad * p.precioActual) DESC")
    List<com.loloyta.dto.ProductoGastoDto> findGastosPorProducto(@Param("fechaDesde") LocalDateTime fechaDesde,
                                                                 @Param("fechaHasta") LocalDateTime fechaHasta,
                                                                 @Param("productoNombre") String productoNombre,
                                                                 @Param("almacenId") Long almacenId,
                                                                 Pageable pageable);

    @Query("SELECT COUNT(DISTINCT CONCAT(p.id, '-', a.id)) FROM Movimiento m JOIN m.producto p JOIN m.almacen a " +
            "WHERE m.tipo = 'SALIDA' " +
            "AND (m.fecha >= COALESCE(:fechaDesde, m.fecha)) " +
            "AND (m.fecha <= COALESCE(:fechaHasta, m.fecha)) " +
            "AND (CAST(:productoNombre AS string) IS NULL OR CAST(:productoNombre AS string) = '' OR LOWER(p.nombre) LIKE LOWER(CONCAT('%', CAST(:productoNombre AS string), '%'))) " +
            "AND (a.id = COALESCE(:almacenId, a.id))")
    Long countProductosGastos(@Param("fechaDesde") LocalDateTime fechaDesde,
                              @Param("fechaHasta") LocalDateTime fechaHasta,
                              @Param("productoNombre") String productoNombre,
                              @Param("almacenId") Long almacenId);

}