package com.loloyta.model;

import com.loloyta.model.enums.TipoMovimiento;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "movimientos")
public class Movimiento extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)

    @Column(nullable = false)

    private TipoMovimiento tipo;

    /**
     * Referencia generica al documento que origino el movimiento cuando no es una
     * orden, salida o merma (por ejemplo, un pedido del restaurante). No es llave
     * foranea a proposito: el almacen no depende de las tablas de otros modulos.
     */
    @Column(name = "referencia_tipo", length = 30)
    private String referenciaTipo;

    @Column(name = "referencia_id")
    private Long referenciaId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "almacen_id")
    private Almacenes almacen;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "producto_id")
    private Producto producto;

    private BigDecimal cantidad;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "orden_compra_id")
    private OrdenCompra ordenCompra;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "merma_id")
    private Merma merma;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "salida_id")
    private Salida salida;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "almacen_destino_id")
    private Almacenes almacenDestino;

    private LocalDateTime fecha;

	@Column(name = "areas_destino")
	private String areasDestino;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id")
    private Usuario usuario;

    /**
     * Proveedor al que se le compro, copiado de la linea de la orden al
     * confirmarla. Queda congelado a proposito: si despues se cambia el
     * proveedor del producto, esta compra sigue diciendo la verdad.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "proveedor_id")
    private Proveedor proveedor;

    public Movimiento() {}

    public Proveedor getProveedor() { return proveedor; }
    public void setProveedor(Proveedor proveedor) { this.proveedor = proveedor; }

    public String getReferenciaTipo() { return referenciaTipo; }
    public void setReferenciaTipo(String referenciaTipo) { this.referenciaTipo = referenciaTipo; }

    public Long getReferenciaId() { return referenciaId; }
    public void setReferenciaId(Long referenciaId) { this.referenciaId = referenciaId; }

	public TipoMovimiento getTipo() {
		return tipo;
	}

	public String getAreasDestino() { return areasDestino; }
	public void setAreasDestino(String areasDestino) { this.areasDestino = areasDestino; }

	public void setTipo(TipoMovimiento tipo) {
		this.tipo = tipo;
	}

	public Almacenes getAlmacen() {
		return almacen;
	}

	public void setAlmacen(Almacenes almacen) {
		this.almacen = almacen;
	}

	public Producto getProducto() {
		return producto;
	}

	public void setProducto(Producto producto) {
		this.producto = producto;
	}

	public BigDecimal getCantidad() {
		return cantidad;
	}

	public void setCantidad(BigDecimal cantidad) {
		this.cantidad = cantidad;
	}

	public OrdenCompra getOrdenCompra() {
		return ordenCompra;
	}

	public void setOrdenCompra(OrdenCompra ordenCompra) {
		this.ordenCompra = ordenCompra;
	}

	public Salida getSalida() {
		return salida;
	}

	public void setSalida(Salida salida) {
		this.salida = salida;
	}

	public LocalDateTime getFecha() {
		return fecha;
	}

	public void setFecha(LocalDateTime fecha) {
		this.fecha = fecha;
	}

	public Usuario getUsuario() {
		return usuario;
	}

	public void setUsuario(Usuario usuario) {
		this.usuario = usuario;
	}

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public Merma getMerma() {
		return merma;
	}

	public void setMerma(Merma merma) {
		this.merma = merma;
	}
	
	public Almacenes getAlmacenDestino() {
	    return almacenDestino;
	}

	public void setAlmacenDestino(Almacenes almacenDestino) {
	    this.almacenDestino = almacenDestino;
	}
	
	
	
	
    
    
    
    
    
}