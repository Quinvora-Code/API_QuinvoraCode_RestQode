package com.loloyta.model;

import com.loloyta.model.enums.EstadoDocumento;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "mermas")
public class Merma extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "almacen_id")
    private Almacenes almacen;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "motivo_merma_id")
    private MotivoMerma motivo;

    private String observacion;

    private LocalDateTime fecha;

    @Enumerated(EnumType.STRING)

    @Column(nullable = false)

    private EstadoDocumento estado;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id")
    private Usuario usuario;

    public Merma() {
    }

    public Merma(Almacenes almacen, MotivoMerma motivo, String observacion,
                LocalDateTime fecha, EstadoDocumento estado, Usuario usuario) {
        this.almacen = almacen;
        this.motivo = motivo;
        this.observacion = observacion;
        this.fecha = fecha;
        this.estado = estado;
        this.usuario = usuario;
    }

    public Long getId() {
        return id;
    }

    public Almacenes getAlmacen() {
        return almacen;
    }

    public void setAlmacen(Almacenes almacen) {
        this.almacen = almacen;
    }

    public MotivoMerma getMotivo() {
        return motivo;
    }

    public void setMotivo(MotivoMerma motivo) {
        this.motivo = motivo;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getObservacion() {
        return observacion;
    }

    public void setObservacion(String observacion) {
        this.observacion = observacion;
    }

    public LocalDateTime getFecha() {
        return fecha;
    }

    public void setFecha(LocalDateTime fecha) {
        this.fecha = fecha;
    }

    public EstadoDocumento getEstado() {
        return estado;
    }

    public void setEstado(EstadoDocumento estado) {
        this.estado = estado;
    }

    public Usuario getUsuario() {
        return usuario;
    }

    public void setUsuario(Usuario usuario) {
        this.usuario = usuario;
    }
}