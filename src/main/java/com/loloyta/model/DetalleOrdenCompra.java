package com.loloyta.model;

import com.loloyta.model.enums.MetodoPago;

import java.math.BigDecimal;

import jakarta.persistence.*;

@Entity
@Table(name = "detalle_orden_compra")
public class DetalleOrdenCompra extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "orden_compra_id")
    private OrdenCompra ordenCompra;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "producto_id")
    private Producto producto;

    private BigDecimal cantidad;

    @Column(name = "precio_unitario")
    private BigDecimal precioUnitario;

    @Column(name = "importe_total")
    private BigDecimal importeTotal;
    
    @Enumerated(EnumType.STRING)
    
    @Column(name = "metodo_pago")
    
    private MetodoPago metodoPago;

    /** Por que se pidio esta cantidad (queda en la orden cuando viene de una sugerencia). */
    @Column(length = 300)
    private String justificacion;

    /**
     * A quien se le compra este producto en particular. Una misma orden puede
     * repartirse entre varios proveedores, por eso va en la linea y no solo en
     * la cabecera.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "proveedor_id")
    private Proveedor proveedor;

    /**
     * El lote que creo esta linea al confirmarse la compra. Sin este dato,
     * anular tendria que adivinar cual de los lotes del producto fue, y dos
     * compras al mismo precio son indistinguibles.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "lote_id")
    private StockLote lote;

    public String getJustificacion() { return justificacion; }
    public void setJustificacion(String justificacion) { this.justificacion = justificacion; }

    public Proveedor getProveedor() { return proveedor; }
    public void setProveedor(Proveedor proveedor) { this.proveedor = proveedor; }

    public StockLote getLote() { return lote; }
    public void setLote(StockLote lote) { this.lote = lote; }

    public DetalleOrdenCompra() {
    }

	public DetalleOrdenCompra(OrdenCompra ordenCompra, Producto producto, BigDecimal cantidad,
			BigDecimal precioUnitario, BigDecimal importeTotal, MetodoPago metodoPago) {
		this.ordenCompra = ordenCompra;
		this.producto = producto;
		this.cantidad = cantidad;
		this.precioUnitario = precioUnitario;
		this.importeTotal = importeTotal;
		this.metodoPago = metodoPago;
	}

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public OrdenCompra getOrdenCompra() {
		return ordenCompra;
	}

	public void setOrdenCompra(OrdenCompra ordenCompra) {
		this.ordenCompra = ordenCompra;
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

	public BigDecimal getPrecioUnitario() {
		return precioUnitario;
	}

	public void setPrecioUnitario(BigDecimal precioUnitario) {
		this.precioUnitario = precioUnitario;
	}

	public BigDecimal getImporteTotal() {
		return importeTotal;
	}

	public void setImporteTotal(BigDecimal importeTotal) {
		this.importeTotal = importeTotal;
	}

	public MetodoPago getMetodoPago() {
		return metodoPago;
	}

	public void setMetodoPago(MetodoPago metodoPago) {
		this.metodoPago = metodoPago;
	}
    
	
	
    
    


}

    