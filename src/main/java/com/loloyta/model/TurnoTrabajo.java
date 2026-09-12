package com.loloyta.model;

import com.loloyta.model.enums.EstadoTurno;
import com.loloyta.model.enums.TipoTurno;
import jakarta.persistence.*;

import java.time.LocalDateTime;

/** Turno programado de un trabajador y su asistencia real. */
@Entity
@Table(name = "turnos_trabajo")
public class TurnoTrabajo extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "sede_id", nullable = false)
    private Long sedeId;

    @Column(name = "usuario_id", nullable = false)
    private Long usuarioId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoTurno tipo;

    @Column(name = "inicio_programado", nullable = false)
    private LocalDateTime inicioProgramado;

    @Column(name = "fin_programado", nullable = false)
    private LocalDateTime finProgramado;

    @Column(name = "entrada_real")
    private LocalDateTime entradaReal;

    @Column(name = "salida_real")
    private LocalDateTime salidaReal;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EstadoTurno estado = EstadoTurno.PROGRAMADO;

    @Column(length = 250)
    private String observacion;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getSedeId() { return sedeId; }
    public void setSedeId(Long sedeId) { this.sedeId = sedeId; }
    public Long getUsuarioId() { return usuarioId; }
    public void setUsuarioId(Long usuarioId) { this.usuarioId = usuarioId; }
    public TipoTurno getTipo() { return tipo; }
    public void setTipo(TipoTurno tipo) { this.tipo = tipo; }
    public LocalDateTime getInicioProgramado() { return inicioProgramado; }
    public void setInicioProgramado(LocalDateTime inicioProgramado) { this.inicioProgramado = inicioProgramado; }
    public LocalDateTime getFinProgramado() { return finProgramado; }
    public void setFinProgramado(LocalDateTime finProgramado) { this.finProgramado = finProgramado; }
    public LocalDateTime getEntradaReal() { return entradaReal; }
    public void setEntradaReal(LocalDateTime entradaReal) { this.entradaReal = entradaReal; }
    public LocalDateTime getSalidaReal() { return salidaReal; }
    public void setSalidaReal(LocalDateTime salidaReal) { this.salidaReal = salidaReal; }
    public EstadoTurno getEstado() { return estado; }
    public void setEstado(EstadoTurno estado) { this.estado = estado; }
    public String getObservacion() { return observacion; }
    public void setObservacion(String observacion) { this.observacion = observacion; }
}
