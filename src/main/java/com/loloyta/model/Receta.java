package com.loloyta.model;

import jakarta.persistence.*;

import java.math.BigDecimal;

/** Receta de un item de la carta: los insumos del almacen que consume cada preparacion. */
@Entity
@Table(name = "recetas")
public class Receta extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "carta_id", nullable = false, unique = true)
    private Long cartaId;

    /** Porciones que produce la receta; los ingredientes se reparten entre ellas. */
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal rendimiento = BigDecimal.ONE;

    @Column(columnDefinition = "nvarchar(max)")
    private String preparacion;

    @Column(nullable = false)
    private Boolean activo = true;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCartaId() { return cartaId; }
    public void setCartaId(Long cartaId) { this.cartaId = cartaId; }
    public BigDecimal getRendimiento() { return rendimiento; }
    public void setRendimiento(BigDecimal rendimiento) { this.rendimiento = rendimiento; }
    public String getPreparacion() { return preparacion; }
    public void setPreparacion(String preparacion) { this.preparacion = preparacion; }
    public Boolean getActivo() { return activo; }
    public void setActivo(Boolean activo) { this.activo = activo; }
}
