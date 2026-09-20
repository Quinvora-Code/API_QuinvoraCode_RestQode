package com.loloyta.model;

import com.loloyta.model.enums.EstadoDocumento;

import com.loloyta.model.enums.MetodoPago;

import java.math.BigDecimal;

import java.time.LocalDateTime;
import jakarta.persistence.*;

@Entity
@Table(name = "ordenes_compra")
public class OrdenCompra extends EntidadAuditable {

    /** Proveedor de la compra. Opcional: una orden puede reunir compras sueltas. */
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "proveedor_id")
    private Proveedor proveedor;

    public Proveedor getProveedor() { return proveedor; }
    public void setProveedor(Proveedor proveedor) { this.proveedor = proveedor; }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private LocalDateTime fecha;

    @Enumerated(EnumType.STRING)

    @Column(name = "metodo_pago")

    private MetodoPago metodoPago;

    @Column(name = "monto_total")
    private BigDecimal montoTotal;

    @Enumerated(EnumType.STRING)

    @Column(nullable = false)

    private EstadoDocumento estado;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "creado_por")
    private Usuario usuario;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "almacen_id")
    private Almacenes almacenes;

    /** Si partio de una sugerencia del sistema o la armo el usuario a mano. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private com.loloyta.model.enums.OrigenOrden origen = com.loloyta.model.enums.OrigenOrden.MANUAL;

    public com.loloyta.model.enums.OrigenOrden getOrigen() { return origen; }
    public void setOrigen(com.loloyta.model.enums.OrigenOrden origen) { this.origen = origen; }

    public OrdenCompra() {
    }

    public OrdenCompra(LocalDateTime fecha, MetodoPago metodoPago, BigDecimal montoTotal, EstadoDocumento estado, Usuario usuario, Almacenes almacenes) {
        this.fecha = fecha;
        this.metodoPago = metodoPago;
        this.montoTotal = montoTotal;
        this.estado = estado;
        this.usuario = usuario;
        this.almacenes = almacenes;
    }

    public LocalDateTime getFecha() {
        return fecha;
    }

    public void setFecha(LocalDateTime fecha) {
        this.fecha = fecha;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public MetodoPago getMetodoPago() {
        return metodoPago;
    }

    public void setMetodoPago(MetodoPago metodoPago) {
        this.metodoPago = metodoPago;
    }

    public EstadoDocumento getEstado() {
        return estado;
    }

    public void setEstado(EstadoDocumento estado) {
        this.estado = estado;
    }

    public BigDecimal getMontoTotal() {
        return montoTotal;
    }

    public void setMontoTotal(BigDecimal montoTotal) {
        this.montoTotal = montoTotal;
    }

    public Usuario getUsuario() {
        return usuario;
    }

    public void setUsuario(Usuario usuario) {
        this.usuario = usuario;
    }

    public Almacenes getAlmacenes() {
        return almacenes;
    }

    public void setAlmacenes(Almacenes almacenes) {
        this.almacenes = almacenes;
    }
}