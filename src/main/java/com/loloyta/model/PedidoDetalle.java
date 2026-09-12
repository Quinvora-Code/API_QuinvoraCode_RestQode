package com.loloyta.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;

/**
 * Platillo pedido en una cuenta. Es tambien la comanda que ve el panel de cocina:
 * su estado (RECIBIDO, PREPARANDO, LISTO) y el contador de espera viven aqui.
 */
@Entity
@Table(name = "pedido_detalle")
public class PedidoDetalle extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pedido_id", nullable = false)
    private Pedido pedido;

    @Column(name = "carta_id")
    private Long cartaId;

    @Column(nullable = false, length = 150)
    private String nombre;

    @Column(length = 250)
    private String nota;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal cantidad = BigDecimal.ONE;

    @Column(name = "precio_unitario", nullable = false, precision = 12, scale = 2)
    private BigDecimal precioUnitario;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal subtotal;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado_cocina", nullable = false)
    private EstadoCocina estadoCocina = EstadoCocina.RECIBIDO;

    @Column(name = "fecha_envio")
    private LocalDateTime fechaEnvio;

    @Column(name = "fecha_listo")
    private LocalDateTime fechaListo;

    @Column(nullable = false)
    private Boolean anulado = false;

    @PrePersist
    protected void alEnviarACocina() {
        if (fechaEnvio == null) fechaEnvio = LocalDateTime.now();
        recalcularSubtotal();
    }

    public void recalcularSubtotal() {
        BigDecimal cant = cantidad == null ? BigDecimal.ONE : cantidad;
        BigDecimal precio = precioUnitario == null ? BigDecimal.ZERO : precioUnitario;
        subtotal = cant.multiply(precio);
    }

    /** Cambia el estado de cocina y congela o reanuda el contador de espera. */
    public void cambiarEstadoCocina(EstadoCocina nuevo) {
        estadoCocina = nuevo == null ? EstadoCocina.RECIBIDO : nuevo;
        if (estadoCocina == EstadoCocina.LISTO) {
            if (fechaListo == null) fechaListo = LocalDateTime.now();
        } else {
            fechaListo = null;
        }
    }

    /** El comensal vuelve a esperar desde cero cuando el mozo cambia el platillo por otro. */
    public void reiniciarContador() {
        fechaEnvio = LocalDateTime.now();
        fechaListo = null;
        estadoCocina = EstadoCocina.RECIBIDO;
    }

    /** Segundos de espera; se congela en LISTO. Null si no hay fecha de envio. */
    public Long getSegundosEspera() {
        if (fechaEnvio == null) return null;
        LocalDateTime fin;
        if (estadoCocina == EstadoCocina.LISTO) {
            if (fechaListo == null) return null;
            fin = fechaListo;
        } else {
            fin = LocalDateTime.now();
        }
        long segundos = Duration.between(fechaEnvio, fin).getSeconds();
        return Math.max(segundos, 0L);
    }

    /** El mozo solo puede modificar el platillo mientras cocina no lo haya tomado. */
    public boolean isEditable() {
        return !Boolean.TRUE.equals(anulado) && estadoCocina == EstadoCocina.RECIBIDO;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Pedido getPedido() { return pedido; }
    public void setPedido(Pedido pedido) { this.pedido = pedido; }
    public Long getCartaId() { return cartaId; }
    public void setCartaId(Long cartaId) { this.cartaId = cartaId; }
    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    public String getNota() { return nota; }
    public void setNota(String nota) { this.nota = nota; }
    public BigDecimal getCantidad() { return cantidad; }
    public void setCantidad(BigDecimal cantidad) { this.cantidad = cantidad; }
    public BigDecimal getPrecioUnitario() { return precioUnitario; }
    public void setPrecioUnitario(BigDecimal precioUnitario) { this.precioUnitario = precioUnitario; }
    public BigDecimal getSubtotal() { return subtotal; }
    public void setSubtotal(BigDecimal subtotal) { this.subtotal = subtotal; }
    public EstadoCocina getEstadoCocina() { return estadoCocina; }
    public void setEstadoCocina(EstadoCocina estadoCocina) { this.estadoCocina = estadoCocina; }
    public LocalDateTime getFechaEnvio() { return fechaEnvio; }
    public void setFechaEnvio(LocalDateTime fechaEnvio) { this.fechaEnvio = fechaEnvio; }
    public LocalDateTime getFechaListo() { return fechaListo; }
    public void setFechaListo(LocalDateTime fechaListo) { this.fechaListo = fechaListo; }
    public Boolean getAnulado() { return anulado; }
    public void setAnulado(Boolean anulado) { this.anulado = anulado; }
}
