package com.loloyta.model;

import jakarta.persistence.*;

import java.math.BigDecimal;

@Entity
@Table(name = "receta_detalle",
       uniqueConstraints = @UniqueConstraint(columnNames = {"receta_id", "producto_id"}))
public class RecetaDetalle extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "receta_id", nullable = false)
    private Long recetaId;

    @Column(name = "producto_id", nullable = false)
    private Long productoId;

    /** Unidad en que se escribio la cantidad; puede diferir de la unidad del producto (G vs KG). */
    @Column(name = "unidad_medida_id", nullable = false)
    private Long unidadMedidaId;

    @Column(nullable = false, precision = 14, scale = 3)
    private BigDecimal cantidad;

    @Column(name = "merma_porcentaje", nullable = false, precision = 5, scale = 2)
    private BigDecimal mermaPorcentaje = BigDecimal.ZERO;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getRecetaId() { return recetaId; }
    public void setRecetaId(Long recetaId) { this.recetaId = recetaId; }
    public Long getProductoId() { return productoId; }
    public void setProductoId(Long productoId) { this.productoId = productoId; }
    public Long getUnidadMedidaId() { return unidadMedidaId; }
    public void setUnidadMedidaId(Long unidadMedidaId) { this.unidadMedidaId = unidadMedidaId; }
    public BigDecimal getCantidad() { return cantidad; }
    public void setCantidad(BigDecimal cantidad) { this.cantidad = cantidad; }
    public BigDecimal getMermaPorcentaje() { return mermaPorcentaje; }
    public void setMermaPorcentaje(BigDecimal mermaPorcentaje) { this.mermaPorcentaje = mermaPorcentaje; }
}
