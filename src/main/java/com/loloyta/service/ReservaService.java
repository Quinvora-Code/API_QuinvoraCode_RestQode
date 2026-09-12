package com.loloyta.service;

import com.loloyta.model.MesaRestaurante;
import com.loloyta.model.Reserva;
import com.loloyta.model.enums.EstadoReserva;
import com.loloyta.repository.MesaRestauranteRepository;
import com.loloyta.repository.ReservaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

@Service
public class ReservaService {

    /** Una reserva ocupa la mesa este tiempo antes y despues de su hora. */
    private static final long HORAS_BLOQUEO_MESA = 2;

    private static final Map<EstadoReserva, Set<EstadoReserva>> TRANSICIONES = Map.of(
            EstadoReserva.PENDIENTE, EnumSet.of(EstadoReserva.CONFIRMADA, EstadoReserva.CANCELADA, EstadoReserva.SENTADA, EstadoReserva.NO_ASISTIO),
            EstadoReserva.CONFIRMADA, EnumSet.of(EstadoReserva.SENTADA, EstadoReserva.CANCELADA, EstadoReserva.NO_ASISTIO),
            EstadoReserva.SENTADA, EnumSet.noneOf(EstadoReserva.class),
            EstadoReserva.CANCELADA, EnumSet.noneOf(EstadoReserva.class),
            EstadoReserva.NO_ASISTIO, EnumSet.noneOf(EstadoReserva.class));

    private final ReservaRepository reservaRepository;
    private final MesaRestauranteRepository mesaRepository;
    private final ConfiguracionService configuracionService;

    public ReservaService(ReservaRepository reservaRepository, MesaRestauranteRepository mesaRepository,
                          ConfiguracionService configuracionService) {
        this.reservaRepository = reservaRepository;
        this.mesaRepository = mesaRepository;
        this.configuracionService = configuracionService;
    }

    @Transactional
    public Reserva guardar(Reserva datos) {
        if (datos.getNombreContacto() == null || datos.getNombreContacto().trim().length() < 2) {
            throw new IllegalStateException("Indica el nombre de quien reserva.");
        }
        if (datos.getFechaHora() == null) {
            throw new IllegalStateException("Indica la fecha y hora de la reserva.");
        }
        if (datos.getPersonas() == null || datos.getPersonas() < 1) {
            throw new IllegalStateException("La reserva debe ser para al menos una persona.");
        }

        Reserva reserva = datos.getId() == null
                ? new Reserva()
                : reservaRepository.findById(datos.getId()).orElseThrow(() -> new IllegalStateException("La reserva no existe."));

        if (datos.getId() == null && datos.getFechaHora().isBefore(LocalDateTime.now().minusMinutes(5))) {
            throw new IllegalStateException("La fecha de la reserva ya paso.");
        }
        if (datos.getId() != null && !TRANSICIONES.get(reserva.getEstado()).contains(EstadoReserva.CONFIRMADA)
                && reserva.getEstado() != EstadoReserva.PENDIENTE) {
            throw new IllegalStateException("Solo se pueden editar reservas pendientes o confirmadas.");
        }

        if (datos.getMesaId() != null) {
            MesaRestaurante mesa = mesaRepository.findById(datos.getMesaId())
                    .orElseThrow(() -> new IllegalStateException("La mesa no existe."));
            boolean ocupada = reservaRepository.findByMesaIdAndEstadoInAndFechaHoraBetween(
                    mesa.getId(), EnumSet.of(EstadoReserva.PENDIENTE, EstadoReserva.CONFIRMADA),
                    datos.getFechaHora().minusHours(HORAS_BLOQUEO_MESA), datos.getFechaHora().plusHours(HORAS_BLOQUEO_MESA))
                    .stream().anyMatch(r -> !r.getId().equals(datos.getId()));
            if (ocupada) {
                throw new IllegalStateException("La mesa " + mesa.getNumero() + " ya tiene una reserva cercana a ese horario.");
            }
        }

        reserva.setSedeId(reserva.getSedeId() != null ? reserva.getSedeId() : configuracionService.sedePrincipalId());
        reserva.setClienteId(datos.getClienteId());
        reserva.setMesaId(datos.getMesaId());
        reserva.setNombreContacto(datos.getNombreContacto().trim());
        reserva.setTelefono(datos.getTelefono());
        reserva.setFechaHora(datos.getFechaHora());
        reserva.setPersonas(datos.getPersonas());
        reserva.setObservacion(datos.getObservacion());
        return reservaRepository.save(reserva);
    }

    @Transactional
    public Reserva cambiarEstado(Long id, EstadoReserva nuevo) {
        Reserva reserva = reservaRepository.findById(id)
                .orElseThrow(() -> new IllegalStateException("La reserva no existe."));
        if (nuevo == null || !TRANSICIONES.get(reserva.getEstado()).contains(nuevo)) {
            throw new IllegalStateException("No se puede pasar de " + reserva.getEstado() + " a " + nuevo + ".");
        }
        reserva.setEstado(nuevo);
        return reservaRepository.save(reserva);
    }
}
