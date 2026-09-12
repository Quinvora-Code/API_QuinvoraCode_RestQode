package com.loloyta.model;

import com.loloyta.model.enums.OrigenPrecio;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "producto_precio_historial")
public class ProductoPrecioHistorial extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "producto_id", nullable = false)
    private Long productoId;

    @Column(name = "precio_anterior", precision = 14, scale = 4)
    private BigDecimal precioAnterior;

    @Column(name = "precio_nuevo", nullable = false, precision = 14, scale = 4)
    private BigDecimal precioNuevo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OrigenPrecio origen;

    /** Id del documento que provoco el cambio (por ejemplo, la orden de compra). */
    @Column(name = "referencia_id")
    private Long referenciaId;

    @Column(nullable = false)
    private LocalDateTime fecha;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getProductoId() { return productoId; }
    public void setProductoId(Long productoId) { this.productoId = productoId; }
    public BigDecimal getPrecioAnterior() { return precioAnterior; }
    public void setPrecioAnterior(BigDecimal precioAnterior) { this.precioAnterior = precioAnterior; }
    public BigDecimal getPrecioNuevo() { return precioNuevo; }
    public void setPrecioNuevo(BigDecimal precioNuevo) { this.precioNuevo = precioNuevo; }
    public OrigenPrecio getOrigen() { return origen; }
    public void setOrigen(OrigenPrecio origen) { this.origen = origen; }
    public Long getReferenciaId() { return referenciaId; }
    public void setReferenciaId(Long referenciaId) { this.referenciaId = referenciaId; }
    public LocalDateTime getFecha() { return fecha; }
    public void setFecha(LocalDateTime fecha) { this.fecha = fecha; }
}
