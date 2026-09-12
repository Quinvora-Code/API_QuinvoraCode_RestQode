package com.loloyta.model;

import com.loloyta.model.enums.TipoConfiguracion;
import jakarta.persistence.*;

/** Parametro del sistema en formato clave-valor. */
@Entity
@Table(name = "configuracion")
public class Configuracion extends EntidadAuditable {

    @Id
    @Column(length = 80)
    private String clave;

    @Column(length = 500)
    private String valor;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoConfiguracion tipo = TipoConfiguracion.TEXTO;

    @Column(nullable = false, length = 40)
    private String grupo;

    @Column(length = 250)
    private String descripcion;

    @Column(nullable = false)
    private Boolean editable = true;

    public String getClave() { return clave; }
    public void setClave(String clave) { this.clave = clave; }
    public String getValor() { return valor; }
    public void setValor(String valor) { this.valor = valor; }
    public TipoConfiguracion getTipo() { return tipo; }
    public void setTipo(TipoConfiguracion tipo) { this.tipo = tipo; }
    public String getGrupo() { return grupo; }
    public void setGrupo(String grupo) { this.grupo = grupo; }
    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) { this.descripcion = descripcion; }
    public Boolean getEditable() { return editable; }
    public void setEditable(Boolean editable) { this.editable = editable; }
}
