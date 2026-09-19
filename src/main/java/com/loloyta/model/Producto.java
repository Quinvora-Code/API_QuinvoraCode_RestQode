package com.loloyta.model;

import java.math.BigDecimal;


import jakarta.persistence.*;
import jakarta.validation.constraints.*;

import java.time.LocalDateTime;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

@Entity
@Table(name = "productos")
public class Producto extends EntidadAuditable {

    /**
     * Fuente de verdad de la unidad. La columna unidad_medida (texto) se conserva como
     * codigo desnormalizado para listados y reportes, y se sincroniza sola al guardar.
     */
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "unidad_medida_id")
    private UnidadMedida unidad;

    public UnidadMedida getUnidad() { return unidad; }
    public void setUnidad(UnidadMedida unidad) { this.unidad = unidad; }

    @PrePersist
    @PreUpdate
    protected void sincronizarCodigoUnidad() {
        if (unidad != null && unidad.getCodigo() != null) {
            unidadMedida = unidad.getCodigo();
        }
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "El nombre es obligatorio")
    @Size(min = 2, max = 80, message = "El nombre debe tener entre 2 y 80 caracteres")
    private String nombre;

    @Size(max = 180, message = "La descripción no debe superar 180 caracteres")
    private String descripcion;

    @NotNull(message = "La categoría es obligatoria")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "categoria_id")
    private Categorias categoria;

    @NotBlank(message = "La unidad de medida es obligatoria")
    @Size(max = 20, message = "La unidad no debe superar 20 caracteres")
    @Column(name = "unidad_medida")
    private String unidadMedida;

    @NotNull(message = "El stock mínimo es obligatorio")
    @DecimalMin(value = "0.0", inclusive = true, message = "El stock mínimo no puede ser negativo")
    @Column(name = "stock_minimo")
    private BigDecimal stockMinimo;

    @NotNull(message = "El estado activo es obligatorio")
    private Boolean activo;
    
    @NotNull(message = "El precio es obligatorio")
    @DecimalMin(value = "0.0", inclusive = true, message = "El precio no puede ser negativo")
    @Column(name = "precio_actual")
    private BigDecimal precioActual;

    /** Dias que dura el producto antes de vencerse: limita cuanto conviene comprar de una vez. */
    @Column(name = "vida_util_dias")
    private Integer vidaUtilDias;

    /** Presentacion de compra: caja de 12, saco de 50 kg. La sugerencia redondea a este multiplo. */
    @Column(name = "multiplo_compra")
    private BigDecimal multiploCompra;

    public Integer getVidaUtilDias() { return vidaUtilDias; }
    public void setVidaUtilDias(Integer vidaUtilDias) { this.vidaUtilDias = vidaUtilDias; }

    public BigDecimal getMultiploCompra() { return multiploCompra; }
    public void setMultiploCompra(BigDecimal multiploCompra) { this.multiploCompra = multiploCompra; }

    public Producto() {
    }

    public Producto(String nombre, String descripcion, Categorias categoria, String unidadMedida, BigDecimal stockMinimo, Boolean activo, LocalDateTime fechaCreacion, BigDecimal precioActual) {
        this.nombre = nombre;
        this.descripcion = descripcion;
        this.categoria = categoria;
        this.unidadMedida = unidadMedida;
        this.stockMinimo = stockMinimo;
        this.activo = activo;
        setFechaCreacion(fechaCreacion);
        this.precioActual = precioActual;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public void setDescripcion(String descripcion) {
        this.descripcion = descripcion;
    }

    public String getUnidadMedida() {
        return unidadMedida;
    }

    public void setUnidadMedida(String unidadMedida) {
        this.unidadMedida = unidadMedida;
    }

    public Categorias getCategoria() {
        return categoria;
    }

    public void setCategoria(Categorias categoria) {
        this.categoria = categoria;
    }

    public BigDecimal getStockMinimo() {
        return stockMinimo;
    }

    public void setStockMinimo(BigDecimal stockMinimo) {
        this.stockMinimo = stockMinimo;
    }

    public Boolean getActivo() {
        return activo;
    }

    public void setActivo(Boolean activo) {
        this.activo = activo;
    }

	public BigDecimal getPrecioActual() {
		return precioActual;
	}

	public void setPrecioActual(BigDecimal precioActual) {
		this.precioActual = precioActual;
	}
    
    

}
