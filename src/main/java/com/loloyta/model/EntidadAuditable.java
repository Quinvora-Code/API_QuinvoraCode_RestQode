package com.loloyta.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.loloyta.config.auditoria.UsuarioActual;
import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;

import java.time.LocalDateTime;

/**
 * Base de todas las entidades de negocio: completa automaticamente cuando se creo y
 * modifico cada registro y que usuario lo hizo. Las columnas son de solo lectura para
 * los clientes de la API: nadie puede falsear la auditoria enviandolas en un JSON.
 */
@MappedSuperclass
public abstract class EntidadAuditable {

    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    @Column(name = "fecha_creacion", updatable = false)
    private LocalDateTime fechaCreacion;

    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    @Column(name = "fecha_actualizacion")
    private LocalDateTime fechaActualizacion;

    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    @Column(name = "usuario_creacion_id", updatable = false)
    private Long usuarioCreacionId;

    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    @Column(name = "usuario_actualizacion_id")
    private Long usuarioActualizacionId;

    // Nombres propios para que ninguna subclase los sobreescriba por accidente
    @PrePersist
    protected void auditoriaAlCrear() {
        LocalDateTime ahora = LocalDateTime.now();
        Long usuario = UsuarioActual.id().orElse(null);

        if (fechaCreacion == null) fechaCreacion = ahora;
        if (usuarioCreacionId == null) usuarioCreacionId = usuario;
        fechaActualizacion = ahora;
        usuarioActualizacionId = usuario;
    }

    @PreUpdate
    protected void auditoriaAlActualizar() {
        fechaActualizacion = LocalDateTime.now();
        UsuarioActual.id().ifPresent(id -> usuarioActualizacionId = id);
    }

    public LocalDateTime getFechaCreacion() { return fechaCreacion; }
    public void setFechaCreacion(LocalDateTime fechaCreacion) { this.fechaCreacion = fechaCreacion; }

    public LocalDateTime getFechaActualizacion() { return fechaActualizacion; }
    public void setFechaActualizacion(LocalDateTime fechaActualizacion) { this.fechaActualizacion = fechaActualizacion; }

    public Long getUsuarioCreacionId() { return usuarioCreacionId; }
    public void setUsuarioCreacionId(Long usuarioCreacionId) { this.usuarioCreacionId = usuarioCreacionId; }

    public Long getUsuarioActualizacionId() { return usuarioActualizacionId; }
    public void setUsuarioActualizacionId(Long usuarioActualizacionId) { this.usuarioActualizacionId = usuarioActualizacionId; }
}
