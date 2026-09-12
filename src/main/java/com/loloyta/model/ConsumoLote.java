package com.loloyta.model;

import com.loloyta.model.enums.TipoMovimiento;

import java.math.BigDecimal;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "consumo_lote")
public class ConsumoLote extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "lote_id")
    private StockLote lote;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "producto_id")
    private Producto producto;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "almacen_id")
    private Almacenes almacen;

    @Enumerated(EnumType.STRING)

    @Column(name = "tipo_movimiento", nullable = false)

    private TipoMovimiento tipoMovimiento;
    private Long referenciaId;

    private BigDecimal cantidad;
    private BigDecimal costoUnitario;

    private LocalDateTime fecha;

    public ConsumoLote() {
    }

    public Long getId() {
        return id;
    }

    public StockLote getLote() {
        return lote;
    }

    public void setLote(StockLote lote) {
        this.lote = lote;
    }

    public void setId(Long id) {
        this.id = id;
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

    public TipoMovimiento getTipoMovimiento() {
        return tipoMovimiento;
    }

    public void setTipoMovimiento(TipoMovimiento tipoMovimiento) {
        this.tipoMovimiento = tipoMovimiento;
    }

    public Long getReferenciaId() {
        return referenciaId;
    }

    public void setReferenciaId(Long referenciaId) {
        this.referenciaId = referenciaId;
    }

    public BigDecimal getCantidad() {
        return cantidad;
    }

    public void setCantidad(BigDecimal cantidad) {
        this.cantidad = cantidad;
    }

    public BigDecimal getCostoUnitario() {
        return costoUnitario;
    }

    public void setCostoUnitario(BigDecimal costoUnitario) {
        this.costoUnitario = costoUnitario;
    }

    public LocalDateTime getFecha() {
        return fecha;
    }

    public void setFecha(LocalDateTime fecha) {
        this.fecha = fecha;
    }
}