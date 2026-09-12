package com.loloyta.dto;

import java.math.BigDecimal;

public class ProductoGastoDto {

    private Long productoId;
    private String productoNombre;
    private Long almacenId;
    private String almacenNombre;
    private BigDecimal precioActual;
    private BigDecimal totalGasto;
    private BigDecimal totalCantidad;

    public ProductoGastoDto(Long productoId, String productoNombre, Long almacenId, String almacenNombre, BigDecimal precioActual, BigDecimal totalGasto, BigDecimal totalCantidad) {
        this.productoId = productoId;
        this.productoNombre = productoNombre;
        this.almacenId = almacenId;
        this.almacenNombre = almacenNombre;
        this.precioActual = precioActual;
        this.totalGasto = totalGasto;
        this.totalCantidad = totalCantidad;
    }

    public ProductoGastoDto(Long productoId, String productoNombre, Long almacenId, String almacenNombre, BigDecimal precioActual, Number totalGasto, Number totalCantidad) {
        this.productoId = productoId;
        this.productoNombre = productoNombre;
        this.almacenId = almacenId;
        this.almacenNombre = almacenNombre;
        this.precioActual = precioActual;
        this.totalGasto = totalGasto == null ? BigDecimal.ZERO : new BigDecimal(totalGasto.toString());
        this.totalCantidad = totalCantidad == null ? BigDecimal.ZERO : new BigDecimal(totalCantidad.toString());
    }

    public Long getProductoId() {
        return productoId;
    }

    public String getProductoNombre() {
        return productoNombre;
    }

    public Long getAlmacenId() {
        return almacenId;
    }

    public String getAlmacenNombre() {
        return almacenNombre;
    }

    public BigDecimal getPrecioActual() {
        return precioActual;
    }

    public BigDecimal getTotalGasto() {
        return totalGasto;
    }

    public BigDecimal getTotalCantidad() {
        return totalCantidad;
    }
}
