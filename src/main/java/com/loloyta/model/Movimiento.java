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

    /**
     * El documento que lo origino fue anulado. El movimiento se queda en el
     * historial como constancia, pero los reportes y el calculo de consumo
     * dejan de sumarlo.
     */
    @Column(nullable = false)
    private Boolean anulado = false;

    /**
     * Lo que costaba la unidad cuando ocurrio el movimiento. Sin esto, los
     * reportes valorizan el pasado con el precio de hoy y el historial cambia
     * cada vez que cambia la lista de precios.
     */
    @Column(name = "precio_unitario", precision = 14, scale = 4)
    private java.math.BigDecimal precioUnitario;

    public Movimiento() {}

    public Boolean getAnulado() { return anulado; }
    public void setAnulado(Boolean anulado) { this.anulado = anulado; }

    public java.math.BigDecimal getPrecioUnitario() { return precioUnitario; }
    public void setPrecioUnitario(java.math.BigDecimal precioUnitario) { this.precioUnitario = precioUnitario; }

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