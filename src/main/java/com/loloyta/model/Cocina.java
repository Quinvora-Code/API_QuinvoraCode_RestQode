package com.loloyta.model;

import com.fasterxml.jackson.annotation.JsonIgnore;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import jakarta.persistence.*;

@Entity
@Table(name = "cocina")
public class Cocina {

    /** Minutos a partir de los cuales el pedido se pinta en amarillo (y se considera urgente). */
    public static final int MINUTOS_ALERTA = 15;
    /** Minutos a partir de los cuales el pedido se pinta en rojo. */
    public static final int MINUTOS_CRITICO = 30;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "cocina_id")
    private int id;

    private String nombre;
    private String detalle;
    private boolean activo = true;

    @Column(name = "numero_mesa")
    private int numeroMesa;

    @Column(nullable = false)
    private BigDecimal precio;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado", length = 20)
    private EstadoCocina estado = EstadoCocina.RECIBIDO;

    /**
     * Momento en que el mozo envió el platillo a cocina: inicio del contador de espera.
     * No se expone en JSON; al cliente le llega {@code segundosEspera} ya calculado por el
     * servidor, para que el contador no dependa de la hora del navegador.
     */
    @JsonIgnore
    @Column(name = "fecha_envio")
    private LocalDateTime fechaEnvio;

    /** Momento en que cocina lo marcó como LISTO: congela el contador. */
    @JsonIgnore
    @Column(name = "fecha_listo")
    private LocalDateTime fechaListo;

    @PrePersist
    public void alCrear() {
        if (fechaEnvio == null) fechaEnvio = LocalDateTime.now();
        if (estado == null) estado = EstadoCocina.RECIBIDO;
    }

    // Generar Getters y Setters
    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    public String getDetalle() { return detalle; }
    public void setDetalle(String detalle) { this.detalle = detalle; }
    public boolean isActivo() { return activo; }
    public void setActivo(boolean activo) { this.activo = activo; }
    public int getNumeroMesa() { return numeroMesa; }
    public void setNumeroMesa(int numeroMesa) { this.numeroMesa = numeroMesa; }
    public BigDecimal getPrecio() { return precio; }
    public void setPrecio(BigDecimal precio) { this.precio = precio; }

    public EstadoCocina getEstado() { return estado == null ? EstadoCocina.RECIBIDO : estado; }

    /**
     * Cambia el estado y mantiene sincronizado el flag {@code activo} (el mozo solo puede
     * editar mientras el platillo sigue en RECIBIDO) y la marca de tiempo de fin de espera.
     */
    public void setEstado(EstadoCocina estado) {
        this.estado = (estado == null) ? EstadoCocina.RECIBIDO : estado;
        this.activo = (this.estado == EstadoCocina.RECIBIDO);
        if (this.estado == EstadoCocina.LISTO) {
            if (this.fechaListo == null) this.fechaListo = LocalDateTime.now();
        } else {
            this.fechaListo = null;
        }
    }

    public LocalDateTime getFechaEnvio() { return fechaEnvio; }
    public void setFechaEnvio(LocalDateTime fechaEnvio) { this.fechaEnvio = fechaEnvio; }
    public LocalDateTime getFechaListo() { return fechaListo; }
    public void setFechaListo(LocalDateTime fechaListo) { this.fechaListo = fechaListo; }

    /**
     * Reinicia el contador de espera: se usa cuando el mozo cambia el platillo por otro,
     * porque el comensal vuelve a empezar a esperar desde cero.
     */
    public void reiniciarContador() {
        this.fechaEnvio = LocalDateTime.now();
        this.fechaListo = null;
        setEstado(EstadoCocina.RECIBIDO);
    }

    /**
     * Segundos que lleva esperando el comensal. Se congela cuando el platillo está LISTO.
     * Devuelve null si el pedido no tiene fecha de envío registrada.
     */
    @Transient
    public Long getSegundosEspera() {
        if (fechaEnvio == null) return null;
        LocalDateTime fin;
        if (getEstado() == EstadoCocina.LISTO) {
            // Pedidos antiguos (previos al contador) no tienen hora de entrega: no se puede saber
            if (fechaListo == null) return null;
            fin = fechaListo;
        } else {
            fin = LocalDateTime.now();
        }
        long segundos = Duration.between(fechaEnvio, fin).getSeconds();
        return segundos < 0 ? 0L : segundos;
    }

    /** Un pedido es urgente si no está listo y ya superó el umbral de alerta. */
    @Transient
    public boolean isUrgente() {
        if (getEstado() == EstadoCocina.LISTO) return false;
        Long segundos = getSegundosEspera();
        return segundos != null && segundos >= MINUTOS_ALERTA * 60L;
    }
}
