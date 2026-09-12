package com.loloyta.repository;

import com.loloyta.model.CajaTurno;
import com.loloyta.model.enums.EstadoCaja;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CajaTurnoRepository extends JpaRepository<CajaTurno, Long> {
    Optional<CajaTurno> findFirstBySedeIdAndEstadoOrderByIdDesc(Long sedeId, EstadoCaja estado);
}
