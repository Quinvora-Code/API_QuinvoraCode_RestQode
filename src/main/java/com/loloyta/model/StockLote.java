package com.loloyta.model;

import java.math.BigDecimal;

import java.time.LocalDateTime;

import jakarta.persistence.*;

@Entity
@Table(name = "stock_lote")
public class StockLote extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long loteId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "producto_id")
    private Producto producto;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "almacen_id")
    private Almacenes almacen;

    private BigDecimal cantidadInicial;
    private BigDecimal cantidadDisponible;
    private BigDecimal costoUnitario;
    
    private String codigoLote;

    private LocalDateTime fechaIngreso;
    private LocalDateTime fechaVencimiento;

    private Boolean activo;

	public Long getLoteId() {
		return loteId;
	}

	public void setLoteId(Long loteId) {
		this.loteId = loteId;
	}

	public Producto getProducto() {
		return producto;
	}

	public void setProducto(Producto producto) {
		this.producto = producto;
	}

	public Almacenes getAlmacen() {
		return almacen;
	}

	public void setAlmacen(Almacenes almacen) {
		this.almacen = almacen;
	}

	public BigDecimal getCantidadInicial() {
		return cantidadInicial;
	}

	public void setCantidadInicial(BigDecimal cantidadInicial) {
		this.cantidadInicial = cantidadInicial;
	}

	public BigDecimal getCantidadDisponible() {
		return cantidadDisponible;
	}

	public void setCantidadDisponible(BigDecimal cantidadDisponible) {
		this.cantidadDisponible = cantidadDisponible;
	}

	public BigDecimal getCostoUnitario() {
		return costoUnitario;
	}

	public void setCostoUnitario(BigDecimal costoUnitario) {
		this.costoUnitario = costoUnitario;
	}

	public LocalDateTime getFechaIngreso() {
		return fechaIngreso;
	}

	public void setFechaIngreso(LocalDateTime fechaIngreso) {
		this.fechaIngreso = fechaIngreso;
	}

	public LocalDateTime getFechaVencimiento() {
		return fechaVencimiento;
	}

	public void setFechaVencimiento(LocalDateTime fechaVencimiento) {
		this.fechaVencimiento = fechaVencimiento;
	}

	public Boolean getActivo() {
		return activo;
	}

	public void setActivo(Boolean activo) {
		this.activo = activo;
	}

	public String getCodigoLote() {
		return codigoLote;
	}

	public void setCodigoLote(String stockLote) {
		this.codigoLote = stockLote;
	}
	
	
    
    



}