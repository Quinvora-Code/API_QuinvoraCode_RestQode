package com.loloyta.repository;
import com.loloyta.dto.MovimientoFlatDto;
import org.springframework.data.domain.Pageable;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import com.loloyta.model.Movimiento;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MovimientoRepository extends JpaRepository<Movimiento, Long> {

    List<Movimiento> findByOrdenCompraId(Long ordenId);

    List<Movimiento> findBySalidaId(Long salidaId);
    
    List<Movimiento> findByMermaId(Long mermaId);
    
    List<Movimiento> findAllByOrderByFechaDesc();

    @Query("SELECT m.id FROM Movimiento m ORDER BY m.fecha DESC")
    List<Long> findTopMovimientoIds(Pageable pageable);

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

}