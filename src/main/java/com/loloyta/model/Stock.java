package com.loloyta.model;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
    name = "stock",
    uniqueConstraints = {
        @UniqueConstraint(columnNames = {"almacen_id", "producto_id"})
    }
)
public class Stock extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "almacen_id", nullable = false)
    private Almacenes almacenes;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "producto_id", nullable = false)
    private Producto producto;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "proveedor_id")
    private Proveedor proveedor;

    private BigDecimal cantidad;

    @Column(name = "ultima_actualizacion")
    private LocalDateTime ultimaActualizacion;

    /* ---------------- Politica de reposicion (por producto y almacen) ----------------
       Con politicaAutomatica = true el sistema calcula minimo y maximo desde el consumo
       real; con false manda lo que el almacenero escribio a mano.                      */

    @Column(name = "stock_minimo")
    private BigDecimal stockMinimo;

    @Column(name = "stock_maximo")
    private BigDecimal stockMaximo;

    /** Dias de consumo que debe cubrir una compra; si es null se usa el parametro general. */
    @Column(name = "dias_cobertura")
    private Integer diasCobertura;

    @Column(name = "politica_automatica", nullable = false)
    private Boolean politicaAutomatica = true;

    public BigDecimal getStockMinimo() { return stockMinimo; }
    public void setStockMinimo(BigDecimal stockMinimo) { this.stockMinimo = stockMinimo; }

    public BigDecimal getStockMaximo() { return stockMaximo; }
    public void setStockMaximo(BigDecimal stockMaximo) { this.stockMaximo = stockMaximo; }

    public Integer getDiasCobertura() { return diasCobertura; }
    public void setDiasCobertura(Integer diasCobertura) { this.diasCobertura = diasCobertura; }

    public Boolean getPoliticaAutomatica() { return politicaAutomatica; }
    public void setPoliticaAutomatica(Boolean politicaAutomatica) { this.politicaAutomatica = politicaAutomatica; }

    public Stock() {
    }

    public Stock(Almacenes almacenes, Producto producto, Proveedor proveedor,
                 BigDecimal cantidad, LocalDateTime ultimaActualizacion) {
        this.almacenes = almacenes;
        this.producto = producto;
        this.proveedor = proveedor;
        this.cantidad = cantidad;
        this.ultimaActualizacion = ultimaActualizacion;
    }

    public Long getId() {
        return id;
    }

    public Almacenes getAlmacenes() {
        return almacenes;
    }

    public void setAlmacenes(Almacenes almacenes) {
        this.almacenes = almacenes;
    }

    public Producto getProducto() {
        return producto;
    }

    public void setProducto(Producto producto) {
        this.producto = producto;
    }

    public Proveedor getProveedor() {
        return proveedor;
    }

    public void setProveedor(Proveedor proveedor) {
        this.proveedor = proveedor;
    }

    public BigDecimal getCantidad() {
        return cantidad;
    }

    public void setCantidad(BigDecimal cantidad) {
        this.cantidad = cantidad;
    }

    public LocalDateTime getUltimaActualizacion() {
        return ultimaActualizacion;
    }

    public void setUltimaActualizacion(LocalDateTime ultimaActualizacion) {
        this.ultimaActualizacion = ultimaActualizacion;
    }
}