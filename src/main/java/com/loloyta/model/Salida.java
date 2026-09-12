package com.loloyta.model;

import com.loloyta.model.enums.TipoDestino;

import com.loloyta.model.enums.EstadoDocumento;

import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "salidas")
public class Salida extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private LocalDateTime fecha;

    @Enumerated(EnumType.STRING)

    @Column(nullable = false)

    private EstadoDocumento estado;
    
    @Enumerated(EnumType.STRING)
    
    private TipoDestino tipoDestino;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "almacen_destino_id")
    private Almacenes almacenDestino;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "almacen_id")
    private Almacenes almacenes;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "local_id")
    private Locales locales;

	@Column(name = "areas_destino")
	private String areasDestino;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id")
    private Usuario usuario;

    public Salida() {}

	public Salida(LocalDateTime fecha, EstadoDocumento estado, Almacenes almacenes, Locales locales, Usuario usuario, TipoDestino tipoDestino) {
		this.fecha = fecha;
		this.estado = estado;
		this.almacenes = almacenes;
		this.locales = locales;
		this.usuario = usuario;
		this.tipoDestino = tipoDestino;
	}

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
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

	public Almacenes getAlmacenes() {
		return almacenes;
	}

	public void setAlmacenes(Almacenes almacenes) {
		this.almacenes = almacenes;
	}

	public Locales getLocales() {
		return locales;
	}

	public void setLocales(Locales locales) {
		this.locales = locales;
	}

	public Usuario getUsuario() {
		return usuario;
	}

	public void setUsuario(Usuario usuario) {
		this.usuario = usuario;
	}

	public TipoDestino getTipoDestino() {
	    return tipoDestino;
	}

	public void setTipoDestino(TipoDestino tipoDestino) {
	    this.tipoDestino = tipoDestino;
	}

	public Almacenes getAlmacenDestino() {
	    return almacenDestino;
	}

	public void setAlmacenDestino(Almacenes almacenDestino) {
	    this.almacenDestino = almacenDestino;
	}

	public String getAreasDestino() { return areasDestino; }
	public void setAreasDestino(String areasDestino) { this.areasDestino = areasDestino; }
	
    
    
}

   