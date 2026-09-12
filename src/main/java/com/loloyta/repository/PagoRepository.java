package com.loloyta.repository;

import com.loloyta.model.Pago;
import com.loloyta.model.enums.MetodoPago;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;

public interface PagoRepository extends JpaRepository<Pago, Long> {

    List<Pago> findByPedidoIdOrderByIdAsc(Long pedidoId);

    @Query("SELECT COALESCE(SUM(p.monto), 0) FROM Pago p WHERE p.cajaTurnoId = :turnoId AND p.metodo = :metodo")
    BigDecimal sumarPorTurnoYMetodo(@Param("turnoId") Long turnoId, @Param("metodo") MetodoPago metodo);

    @Query("SELECT p.metodo, COALESCE(SUM(p.monto), 0), COUNT(p) FROM Pago p WHERE p.cajaTurnoId = :turnoId GROUP BY p.metodo")
    List<Object[]> resumenPorMetodo(@Param("turnoId") Long turnoId);
}
