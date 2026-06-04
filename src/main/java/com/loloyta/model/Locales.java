package com.loloyta.model;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonManagedReference;
import jakarta.persistence.*;

@Entity
@Table(name = "locales")
public class Locales {
	
	@Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
	
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "almacen_id")
	private Almacenes almacen;

    private String nombre;

    private String ubicacion;

    private Boolean activo;

	private Boolean tieneAreas = false;

    @Column(name = "fecha_creacion")
    private LocalDateTime fechaCreacion;

	@OneToMany(mappedBy = "local", cascade = CascadeType.ALL, orphanRemoval = true)
	@JsonManagedReference
	private List<Area> areas = new ArrayList<>();

	public Locales() {
	}

    public Locales(String nombre, String ubicacion, Boolean activo, LocalDateTime fechaCreacion) {
        this.nombre = nombre;
        this.ubicacion = ubicacion;
        this.activo = activo;
        this.fechaCreacion = fechaCreacion;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getNombre() {
		return nombre;
	}

	public void setNombre(String nombre) {
		this.nombre = nombre;
	}

	public String getUbicacion() {
		return ubicacion;
	}

	public void setUbicacion(String ubicacion) {
		this.ubicacion = ubicacion;
	}

	public Boolean getActivo() {
		return activo;
	}

	public void setActivo(Boolean activo) {
		this.activo = activo;
	}

    public LocalDateTime getFechaCreacion() {
        return fechaCreacion;
    }

    public void setFechaCreacion(LocalDateTime fechaCreacion) {
        this.fechaCreacion = fechaCreacion;
    }

	public Almacenes getAlmacen() {
		return almacen;
	}

	public void setAlmacen(Almacenes almacen) {
		this.almacen = almacen;
	}

	public Boolean getTieneAreas() {
		return tieneAreas;
	}

	public void setTieneAreas(Boolean tieneAreas) {
		this.tieneAreas = tieneAreas;
	}

	public List<Area> getAreas() {
		return areas;
	}

	public void setAreas(List<Area> areas) {
		this.areas = areas;
		if (areas != null) {

			for (Area area : areas) {
				area.setLocal(this);
			}
		}
	}
    

}
