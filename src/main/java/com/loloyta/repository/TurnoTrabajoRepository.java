package com.loloyta.repository;

import com.loloyta.model.TurnoTrabajo;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;

public interface TurnoTrabajoRepository extends JpaRepository<TurnoTrabajo, Long> {

    /** Cruces de horario del mismo trabajador (excluye el propio turno al editar). */
    @Query("SELECT COUNT(t) FROM TurnoTrabajo t WHERE t.usuarioId = :usuarioId " +
           "AND t.estado <> com.loloyta.model.enums.EstadoTurno.AUSENTE " +
           "AND (:excluirId IS NULL OR t.id <> :excluirId) " +
           "AND t.inicioProgramado < :fin AND t.finProgramado > :inicio")
    long contarCruces(@Param("usuarioId") Long usuarioId, @Param("inicio") LocalDateTime inicio,
                      @Param("fin") LocalDateTime fin, @Param("excluirId") Long excluirId);
}
