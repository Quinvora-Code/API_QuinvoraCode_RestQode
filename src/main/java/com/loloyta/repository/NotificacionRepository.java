package com.loloyta.repository;

import com.loloyta.model.Notificacion;
import com.loloyta.model.enums.TipoNotificacion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface NotificacionRepository extends JpaRepository<Notificacion, Long> {

    Optional<Notificacion> findFirstByTipoAndReferenciaTipoAndReferenciaIdAndResueltaFalse(
            TipoNotificacion tipo, String referenciaTipo, Long referenciaId);

    List<Notificacion> findByTipoAndResueltaFalse(TipoNotificacion tipo);

    /** Pendientes y las resueltas recientes, para que el usuario vea que se atendieron. */
    List<Notificacion> findTop100ByResueltaFalseOrFechaResolucionAfterOrderByFechaDesc(LocalDateTime desde);
}
