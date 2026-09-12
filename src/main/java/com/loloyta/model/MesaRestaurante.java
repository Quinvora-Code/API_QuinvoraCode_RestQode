package com.loloyta.model;

import jakarta.persistence.*;

@Entity
@Table(name = "mesas_restaurante")
public class MesaRestaurante extends EntidadAuditable {

    /** Sede a la que pertenece. Se asigna la sede principal si no se indica. */
    @Column(name = "sede_id")
    private Long sedeId;

    public Long getSedeId() { return sedeId; }
    public void setSedeId(Long sedeId) { this.sedeId = sedeId; }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private Integer numero;

    @Column(nullable = false, length = 100)
    private String nombre;

    @Column(name = "posicion_x")
    private Integer posicionX = 0;

    @Column(name = "posicion_y")
    private Integer posicionY = 0;

    @Column(nullable = false)
    private Boolean activo = true;

    @Column(name = "ancho")
    private Integer ancho = 100;

    @Column(name = "alto")
    private Integer alto = 100;

    public MesaRestaurante() {
    }

    public MesaRestaurante(Integer numero, String nombre, Integer posicionX, Integer posicionY, Boolean activo) {
        this.numero = numero;
        this.nombre = nombre;
        this.posicionX = posicionX;
        this.posicionY = posicionY;
        this.activo = activo;
    }

    // Getters y Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Integer getNumero() { return numero; }
    public void setNumero(Integer numero) { this.numero = numero; }

    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }

    public Integer getPosicionX() { return posicionX; }
    public void setPosicionX(Integer posicionX) { this.posicionX = posicionX; }

    public Integer getPosicionY() { return posicionY; }
    public void setPosicionY(Integer posicionY) { this.posicionY = posicionY; }

    public Boolean getActivo() { return activo; }
    public void setActivo(Boolean activo) { this.activo = activo; }


    public Integer getAncho() { return ancho; }
    public void setAncho(Integer ancho) { this.ancho = ancho; }
    public Integer getAlto() { return alto; }
    public void setAlto(Integer alto) { this.alto = alto; }
}