package com.loloyta.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "proveedores")
public class Proveedor extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String nombre;
    private String ruc;
    private String telefono;
    private String correo;
    private String direccion;

    @Column(name = "estado_sunat")
    private String estadoSunat;

    @Column(name = "condicion_sunat")
    private String condicionSunat;

    private Boolean activo;

    /** Dias que demora en entregar; alimenta el punto de reposicion de la sugerencia de compra. */
    @Column(name = "dias_entrega")
    private Integer diasEntrega;

    /** Compra minima que exige el proveedor: la sugerencia avisa si el pedido no la alcanza. */
    @Column(name = "monto_minimo_pedido")
    private java.math.BigDecimal montoMinimoPedido;

    public Integer getDiasEntrega() { return diasEntrega; }
    public void setDiasEntrega(Integer diasEntrega) { this.diasEntrega = diasEntrega; }

    public java.math.BigDecimal getMontoMinimoPedido() { return montoMinimoPedido; }
    public void setMontoMinimoPedido(java.math.BigDecimal montoMinimoPedido) { this.montoMinimoPedido = montoMinimoPedido; }

    public Proveedor() {
    }

    public Proveedor(String nombre, String ruc, String telefono, String correo,
                     String direccion, String estadoSunat, String condicionSunat,
                     Boolean activo, LocalDateTime fechaCreacion) {
        this.nombre = nombre;
        this.ruc = ruc;
        this.telefono = telefono;
        this.correo = correo;
        this.direccion = direccion;
        this.estadoSunat = estadoSunat;
        this.condicionSunat = condicionSunat;
        this.activo = activo;
        setFechaCreacion(fechaCreacion);
    }

    public Long getId() { return id; }

    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }

    public String getRuc() { return ruc; }
    public void setRuc(String ruc) { this.ruc = ruc; }

    public String getTelefono() { return telefono; }
    public void setTelefono(String telefono) { this.telefono = telefono; }

    public String getCorreo() { return correo; }
    public void setCorreo(String correo) { this.correo = correo; }

    public String getDireccion() { return direccion; }
    public void setDireccion(String direccion) { this.direccion = direccion; }

    public String getEstadoSunat() { return estadoSunat; }
    public void setEstadoSunat(String estadoSunat) { this.estadoSunat = estadoSunat; }

    public String getCondicionSunat() { return condicionSunat; }
    public void setCondicionSunat(String condicionSunat) { this.condicionSunat = condicionSunat; }

    public Boolean getActivo() { return activo; }
    public void setActivo(Boolean activo) { this.activo = activo; }
}