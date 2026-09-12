package com.loloyta.model;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "almacenes")
public class Almacenes extends EntidadAuditable {

    /** Sede a la que pertenece. Se asigna la sede principal si no se indica. */
    @Column(name = "sede_id")
    private Long sedeId;

    public Long getSedeId() { return sedeId; }
    public void setSedeId(Long sedeId) { this.sedeId = sedeId; }
	@Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;


    private String nombre;

    private String ubicacion;

    private Boolean activo;

    @Transient
    private BigDecimal valorTotal;

    public Almacenes() {
		
	}

    public Almacenes(String nombre, LocalDateTime fechaCreacion, Boolean activo, String ubicacion) {
        this.nombre = nombre;
        setFechaCreacion(fechaCreacion);
        this.activo = activo;
        this.ubicacion = ubicacion;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public Boolean getActivo() {
        return activo;
    }

    public void setActivo(Boolean activo) {
        this.activo = activo;
    }

    public String getUbicacion() {
        return ubicacion;
    }

    public void setUbicacion(String ubicacion) {
        this.ubicacion = ubicacion;
    }

    public BigDecimal getValorTotal() {
        return valorTotal;
    }

    public void setValorTotal(BigDecimal valorTotal) {
        this.valorTotal = valorTotal;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }
}

