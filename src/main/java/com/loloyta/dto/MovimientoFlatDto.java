package com.loloyta.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class MovimientoFlatDto {
    private Long id;
    private String tipo;
    private LocalDateTime fecha;
    private BigDecimal cantidad;
    private Double precioActual;
    private String usuarioNombre;
    private String usuarioApellido;
    private String usuarioUsername;
    private Long ordenCompraId;
    private Long salidaId;
    private Long mermaId;

    public MovimientoFlatDto(Long id, String tipo, LocalDateTime fecha, BigDecimal cantidad,
                             Double precioActual, String usuarioNombre, String usuarioApellido, 
                             String usuarioUsername, Long ordenCompraId, Long salidaId, Long mermaId) {
        this.id = id;
        this.tipo = tipo;
        this.fecha = fecha;
        this.cantidad = cantidad;
        this.precioActual = precioActual;
        this.usuarioNombre = usuarioNombre;
        this.usuarioApellido = usuarioApellido;
        this.usuarioUsername = usuarioUsername;
        this.ordenCompraId = ordenCompraId;
        this.salidaId = salidaId;
        this.mermaId = mermaId;
    }

    public Long getId() { return id; }
    public String getTipo() { return tipo; }
    public LocalDateTime getFecha() { return fecha; }
    public BigDecimal getCantidad() { return cantidad; }
    public Double getPrecioActual() { return precioActual; }
    public String getUsuarioNombre() { return usuarioNombre; }
    public String getUsuarioApellido() { return usuarioApellido; }
    public String getUsuarioUsername() { return usuarioUsername; }
    public Long getOrdenCompraId() { return ordenCompraId; }
    public Long getSalidaId() { return salidaId; }
    public Long getMermaId() { return mermaId; }
}