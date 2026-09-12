package com.loloyta.model;

import jakarta.persistence.*;

import java.math.BigDecimal;

/** Producto que ofrece un proveedor, con sus condiciones comerciales. */
@Entity
@Table(name = "proveedor_producto",
       uniqueConstraints = @UniqueConstraint(columnNames = {"proveedor_id", "producto_id"}))
public class ProveedorProducto extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "proveedor_id", nullable = false)
    private Long proveedorId;

    @Column(name = "producto_id", nullable = false)
    private Long productoId;

    @Column(name = "precio_referencial", precision = 14, scale = 4)
    private BigDecimal precioReferencial;

    @Column(name = "tiempo_entrega_dias")
    private Integer tiempoEntregaDias;

    @Column(name = "codigo_proveedor", length = 50)
    private String codigoProveedor;

    @Column(nullable = false)
    private Boolean preferido = false;

    @Column(nullable = false)
    private Boolean activo = true;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getProveedorId() { return proveedorId; }
    public void setProveedorId(Long proveedorId) { this.proveedorId = proveedorId; }
    public Long getProductoId() { return productoId; }
    public void setProductoId(Long productoId) { this.productoId = productoId; }
    public BigDecimal getPrecioReferencial() { return precioReferencial; }
    public void setPrecioReferencial(BigDecimal precioReferencial) { this.precioReferencial = precioReferencial; }
    public Integer getTiempoEntregaDias() { return tiempoEntregaDias; }
    public void setTiempoEntregaDias(Integer tiempoEntregaDias) { this.tiempoEntregaDias = tiempoEntregaDias; }
    public String getCodigoProveedor() { return codigoProveedor; }
    public void setCodigoProveedor(String codigoProveedor) { this.codigoProveedor = codigoProveedor; }
    public Boolean getPreferido() { return preferido; }
    public void setPreferido(Boolean preferido) { this.preferido = preferido; }
    public Boolean getActivo() { return activo; }
    public void setActivo(Boolean activo) { this.activo = activo; }
}
