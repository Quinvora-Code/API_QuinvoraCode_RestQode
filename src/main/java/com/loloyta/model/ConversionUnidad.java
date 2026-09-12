package com.loloyta.model;

import jakarta.persistence.*;

import java.math.BigDecimal;

/**
 * Regla de conversion: 1 unidadOrigen = factor unidadDestino.
 * Sin producto aplica a todos (KG -> G); con producto es propia de ese insumo (1 CAJA = 12 UND).
 */
@Entity
@Table(name = "conversiones_unidad")
public class ConversionUnidad extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "unidad_origen_id", nullable = false)
    private UnidadMedida unidadOrigen;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "unidad_destino_id", nullable = false)
    private UnidadMedida unidadDestino;

    @Column(nullable = false, precision = 18, scale = 6)
    private BigDecimal factor;

    @Column(name = "producto_id")
    private Long productoId;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public UnidadMedida getUnidadOrigen() { return unidadOrigen; }
    public void setUnidadOrigen(UnidadMedida unidadOrigen) { this.unidadOrigen = unidadOrigen; }
    public UnidadMedida getUnidadDestino() { return unidadDestino; }
    public void setUnidadDestino(UnidadMedida unidadDestino) { this.unidadDestino = unidadDestino; }
    public BigDecimal getFactor() { return factor; }
    public void setFactor(BigDecimal factor) { this.factor = factor; }
    public Long getProductoId() { return productoId; }
    public void setProductoId(Long productoId) { this.productoId = productoId; }
}
