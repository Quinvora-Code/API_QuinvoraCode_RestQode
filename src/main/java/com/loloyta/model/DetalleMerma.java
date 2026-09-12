package com.loloyta.model;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "detalle_merma")
public class DetalleMerma extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "merma_id")
    private Merma merma;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "producto_id")
    private Producto producto;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "motivo_merma_id")
    private MotivoMerma motivo;

    private BigDecimal cantidad;

    private BigDecimal precioUnitario;

    public DetalleMerma() { }

    public DetalleMerma(Merma merma, Producto producto, BigDecimal cantidad) {
        this.merma = merma;
        this.producto = producto;
        this.cantidad = cantidad;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Merma getMerma() { return merma; }
    public void setMerma(Merma merma) { this.merma = merma; }

    public BigDecimal getCantidad() { return cantidad; }
    public void setCantidad(BigDecimal cantidad) { this.cantidad = cantidad; }

    public Producto getProducto() { return producto; }
    public void setProducto(Producto producto) { this.producto = producto; }

    public MotivoMerma getMotivo() { return motivo; }
    public void setMotivo(MotivoMerma motivo) { this.motivo = motivo; }

    public BigDecimal getPrecioUnitario() { return precioUnitario; }
    public void setPrecioUnitario(BigDecimal precioUnitario) { this.precioUnitario = precioUnitario; }
}