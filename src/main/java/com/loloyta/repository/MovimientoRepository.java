package com.loloyta.repository;

import com.loloyta.dto.MovimientoFlatDto;
import com.loloyta.model.Movimiento;
import com.loloyta.model.enums.TipoMovimiento;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface MovimientoRepository extends JpaRepository<Movimiento, Long> {

    List<Movimiento> findByOrdenCompraId(Long ordenId);

    /**
     * Movimientos de esos productos en ese almacen posteriores a una fecha.
     * Sirve para avisar que el documento a anular ya tiene actividad encima:
     * cuanto mas atras queda, menos probable es que la mercaderia vuelva.
     */
    @Query("SELECT COUNT(m) FROM Movimiento m " +
            "WHERE m.almacen.id = :almacenId AND m.fecha > :desde AND m.anulado = false " +
            "AND m.producto.id IN :productoIds " +
            "AND m.tipo <> com.loloyta.model.enums.TipoMovimiento.AJUSTE")
    long contarPosteriores(@Param("almacenId") Long almacenId,
                           @Param("desde") LocalDateTime desde,
                           @Param("productoIds") List<Long> productoIds);

    /**
     * Ultima compra de un producto en un almacen, sea de quien sea.
     * Sirve para contar cuando se le compro por ultima vez y detectar si ese
     * dia se le compro a un proveedor distinto del que tiene asignado hoy.
     */
    @Query("SELECT m FROM Movimiento m " +
            "WHERE m.tipo = com.loloyta.model.enums.TipoMovimiento.INGRESO " +
            "AND m.ordenCompra IS NOT NULL " +
            "AND m.producto.id = :productoId " +
            "AND m.almacen.id = :almacenId " +
            "ORDER BY m.id DESC")
    List<Movimiento> findUltimaCompra(@Param("productoId") Long productoId,
                                      @Param("almacenId") Long almacenId,
                                      org.springframework.data.domain.Pageable pagina);

    List<Movimiento> findBySalidaId(Long salidaId);

    List<Movimiento> findByMermaId(Long mermaId);

    List<Movimiento> findAllByOrderByFechaDesc();

    @Query("SELECT m.id FROM Movimiento m ORDER BY m.fecha DESC")
    List<Long> findTopMovimientoIds(Pageable pageable);

    @Query("SELECT m.id FROM Movimiento m " +
            "WHERE (:tipo IS NULL OR m.tipo = :tipo) " +
            "AND (m.fecha >= COALESCE(:fechaDesde, m.fecha)) " +
            "AND (m.fecha <= COALESCE(:fechaHasta, m.fecha)) " +
            "ORDER BY m.fecha DESC")
    List<Long> findIdsByFilters(@Param("tipo") TipoMovimiento tipo,
                                @Param("fechaDesde") LocalDateTime fechaDesde,
                                @Param("fechaHasta") LocalDateTime fechaHasta,
                                Pageable pageable);

    @Query("SELECT COUNT(m) FROM Movimiento m " +
            "WHERE (:tipo IS NULL OR m.tipo = :tipo) " +
            "AND (m.fecha >= COALESCE(:fechaDesde, m.fecha)) " +
            "AND (m.fecha <= COALESCE(:fechaHasta, m.fecha))")
    long countByFilters(@Param("tipo") TipoMovimiento tipo,
                        @Param("fechaDesde") LocalDateTime fechaDesde,
                        @Param("fechaHasta") LocalDateTime fechaHasta);

    @Query("SELECT new com.loloyta.dto.MovimientoFlatDto(" +
            "m.id, m.tipo, m.fecha, m.cantidad, " +
            "COALESCE(" +
            "  m.precioUnitario, " +
            "  (SELECT MAX(doc.precioUnitario) FROM DetalleOrdenCompra doc WHERE doc.ordenCompra.id = oc.id AND doc.producto.id = p.id), " +
            "  (SELECT MAX(ds.precioUnitario) FROM DetalleSalida ds WHERE ds.salida.id = s.id AND ds.producto.id = p.id), " +
            "  (SELECT MAX(dm.precioUnitario) FROM DetalleMerma dm WHERE dm.merma.id = me.id AND dm.producto.id = p.id), " +
            "  p.precioActual), " +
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
            "WHERE m.tipo = com.loloyta.model.enums.TipoMovimiento.SALIDA AND m.anulado = false " +
            "AND (m.fecha >= :fechaDesde AND m.fecha <= :fechaHasta) " +
            "AND (:productoNombre = '' OR LOWER(p.nombre) LIKE LOWER(CONCAT('%', :productoNombre, '%'))) " +
            "AND (:almacenId IS NULL OR a.id = :almacenId) " +
            "GROUP BY p.id, p.nombre, a.id, a.nombre, p.precioActual " +
            "ORDER BY SUM(m.cantidad * p.precioActual) DESC")
    List<com.loloyta.dto.ProductoGastoDto> findGastosPorProducto(@Param("fechaDesde") LocalDateTime fechaDesde,
                                                                 @Param("fechaHasta") LocalDateTime fechaHasta,
                                                                 @Param("productoNombre") String productoNombre,
                                                                 @Param("almacenId") Long almacenId,
                                                                 Pageable pageable);

    @Query("SELECT COUNT(DISTINCT CONCAT(p.id, '-', a.id)) FROM Movimiento m JOIN m.producto p JOIN m.almacen a " +
            "WHERE m.tipo = com.loloyta.model.enums.TipoMovimiento.SALIDA AND m.anulado = false " +
            "AND (m.fecha >= :fechaDesde AND m.fecha <= :fechaHasta) " +
            "AND (:productoNombre = '' OR LOWER(p.nombre) LIKE LOWER(CONCAT('%', :productoNombre, '%'))) " +
            "AND (:almacenId IS NULL OR a.id = :almacenId)")
    Long countProductosGastos(@Param("fechaDesde") LocalDateTime fechaDesde,
                              @Param("fechaHasta") LocalDateTime fechaHasta,
                              @Param("productoNombre") String productoNombre,
                              @Param("almacenId") Long almacenId);


    /** Evita descontar dos veces los insumos de un mismo documento externo (p. ej. un pedido). */
    boolean existsByReferenciaTipoAndReferenciaId(String referenciaTipo, Long referenciaId);

    /**
     * Consumo real por producto y dia en un almacen: base del calculo de reposicion.
     * Cuenta lo que sale del almacen (despachos, consumo por receta y mermas).
     */
    @Query("SELECT m.producto.id, CAST(m.fecha AS date), SUM(m.cantidad) FROM Movimiento m " +
           "WHERE m.almacen.id = :almacenId AND m.fecha >= :desde AND m.anulado = false " +
           "AND m.tipo IN (com.loloyta.model.enums.TipoMovimiento.SALIDA, " +
           "               com.loloyta.model.enums.TipoMovimiento.CONSUMO, " +
           "               com.loloyta.model.enums.TipoMovimiento.MERMA) " +
           "GROUP BY m.producto.id, CAST(m.fecha AS date)")
    List<Object[]> consumoDiarioPorProducto(@Param("almacenId") Long almacenId,
                                            @Param("desde") LocalDateTime desde);

    /** Valor de lo despachado en un periodo, para detectar un gasto fuera de lo normal. */
    @Query("SELECT COALESCE(SUM(m.cantidad * COALESCE(m.producto.precioActual, 0)), 0) FROM Movimiento m " +
           "WHERE m.tipo = com.loloyta.model.enums.TipoMovimiento.SALIDA " +
           "AND m.fecha >= :desde AND m.fecha < :hasta")
    java.math.BigDecimal gastoSalidasEntre(@Param("desde") LocalDateTime desde,
                                           @Param("hasta") LocalDateTime hasta);

    /** Cuantas lineas de salida se registraron en un periodo. */
    @Query("SELECT COUNT(m) FROM Movimiento m " +
           "WHERE m.tipo = com.loloyta.model.enums.TipoMovimiento.SALIDA " +
           "AND m.fecha >= :desde AND m.fecha < :hasta")
    long contarSalidasEntre(@Param("desde") LocalDateTime desde,
                            @Param("hasta") LocalDateTime hasta);
}
