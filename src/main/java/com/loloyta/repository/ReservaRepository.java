package com.loloyta.repository;

import com.loloyta.model.Reserva;
import com.loloyta.model.enums.EstadoReserva;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface ReservaRepository extends JpaRepository<Reserva, Long> {
    List<Reserva> findByMesaIdAndEstadoInAndFechaHoraBetween(Long mesaId, Collection<EstadoReserva> estados,
                                                             LocalDateTime desde, LocalDateTime hasta);
}
