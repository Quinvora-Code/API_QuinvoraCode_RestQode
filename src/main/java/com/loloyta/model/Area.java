package com.loloyta.model;

import jakarta.persistence.*;
import com.fasterxml.jackson.annotation.JsonBackReference;

@Entity
@Table(name = "areas")
public class Area extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String nombre;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "local_id")
    @JsonBackReference
    private Locales local;

    public Area() {}

    public Area(String nombre, Locales local) {
        this.nombre = nombre;
        this.local = local;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }

    public Locales getLocal() { return local; }
    public void setLocal(Locales local) { this.local = local; }
}