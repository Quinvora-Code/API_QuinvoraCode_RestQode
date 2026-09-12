package com.loloyta.service;

import com.loloyta.model.TurnoTrabajo;
import com.loloyta.model.enums.EstadoTurno;
import com.loloyta.repository.TurnoTrabajoRepository;
import com.loloyta.repository.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;

@Service
public class TurnoTrabajoService {

    private final TurnoTrabajoRepository turnoRepository;
    private final UsuarioRepository usuarioRepository;
    private final ConfiguracionService configuracionService;

    public TurnoTrabajoService(TurnoTrabajoRepository turnoRepository, UsuarioRepository usuarioRepository,
                               ConfiguracionService configuracionService) {
        this.turnoRepository = turnoRepository;
        this.usuarioRepository = usuarioRepository;
        this.configuracionService = configuracionService;
    }

    @Transactional
    public TurnoTrabajo programar(TurnoTrabajo datos) {
        if (datos.getUsuarioId() == null || !usuarioRepository.existsById(datos.getUsuarioId())) {
            throw new IllegalStateException("Selecciona un trabajador valido.");
        }
        if (datos.getTipo() == null) {
            throw new IllegalStateException("Selecciona el tipo de turno.");
        }
        if (datos.getInicioProgramado() == null || datos.getFinProgramado() == null
                || !datos.getFinProgramado().isAfter(datos.getInicioProgramado())) {
            throw new IllegalStateException("La hora de fin debe ser posterior a la de inicio.");
        }
        if (Duration.between(datos.getInicioProgramado(), datos.getFinProgramado()).toHours() > 16) {
            throw new IllegalStateException("Un turno no puede superar las 16 horas.");
        }
        if (turnoRepository.contarCruces(datos.getUsuarioId(), datos.getInicioProgramado(), datos.getFinProgramado(), datos.getId()) > 0) {
            throw new IllegalStateException("El trabajador ya tiene un turno que se cruza con ese horario.");
        }

        TurnoTrabajo turno = datos.getId() == null
                ? new TurnoTrabajo()
                : turnoRepository.findById(datos.getId()).orElseThrow(() -> new IllegalStateException("El turno no existe."));
        if (datos.getId() != null && turno.getEstado() != EstadoTurno.PROGRAMADO) {
            throw new IllegalStateException("Solo se pueden editar turnos que aun no empezaron.");
        }

        turno.setSedeId(turno.getSedeId() != null ? turno.getSedeId() : configuracionService.sedePrincipalId());
        turno.setUsuarioId(datos.getUsuarioId());
        turno.setTipo(datos.getTipo());
        turno.setInicioProgramado(datos.getInicioProgramado());
        turno.setFinProgramado(datos.getFinProgramado());
        turno.setObservacion(datos.getObservacion());
        return turnoRepository.save(turno);
    }

    @Transactional
    public TurnoTrabajo marcarEntrada(Long id) {
        TurnoTrabajo turno = obtener(id);
        if (turno.getEstado() != EstadoTurno.PROGRAMADO) {
            throw new IllegalStateException("La entrada ya fue registrada o el turno esta cerrado.");
        }
        turno.setEntradaReal(LocalDateTime.now());
        turno.setEstado(EstadoTurno.EN_CURSO);
        return turnoRepository.save(turno);
    }

    @Transactional
    public TurnoTrabajo marcarSalida(Long id) {
        TurnoTrabajo turno = obtener(id);
        if (turno.getEstado() != EstadoTurno.EN_CURSO) {
            throw new IllegalStateException("Primero registra la entrada del turno.");
        }
        turno.setSalidaReal(LocalDateTime.now());
        turno.setEstado(EstadoTurno.FINALIZADO);
        return turnoRepository.save(turno);
    }

    @Transactional
    public TurnoTrabajo marcarAusente(Long id) {
        TurnoTrabajo turno = obtener(id);
        if (turno.getEstado() != EstadoTurno.PROGRAMADO) {
            throw new IllegalStateException("Solo un turno programado puede marcarse como ausencia.");
        }
        turno.setEstado(EstadoTurno.AUSENTE);
        return turnoRepository.save(turno);
    }

    private TurnoTrabajo obtener(Long id) {
        return turnoRepository.findById(id).orElseThrow(() -> new IllegalStateException("El turno no existe."));
    }
}
