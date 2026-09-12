package com.loloyta.repository;

import com.loloyta.model.CajaMovimiento;
import com.loloyta.model.enums.TipoMovimientoCaja;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;

public interface CajaMovimientoRepository extends JpaRepository<CajaMovimiento, Long> {

    List<CajaMovimiento> findByCajaTurnoIdOrderByFechaAsc(Long cajaTurnoId);

    @Query("SELECT COALESCE(SUM(m.monto), 0) FROM CajaMovimiento m WHERE m.cajaTurnoId = :turnoId AND m.tipo = :tipo")
    BigDecimal sumarPorTipo(@Param("turnoId") Long turnoId, @Param("tipo") TipoMovimientoCaja tipo);
}
