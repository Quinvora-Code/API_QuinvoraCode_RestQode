package com.loloyta.model;

import com.loloyta.model.enums.TipoComprobante;
import jakarta.persistence.*;

/** Serie de numeracion de comprobantes (T001, B001, F001) y su ultimo correlativo usado. */
@Entity
@Table(name = "series_comprobante")
public class SerieComprobante extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "sede_id", nullable = false)
    private Long sedeId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoComprobante tipo;

    @Column(nullable = false, unique = true, length = 4)
    private String serie;

    @Column(name = "ultimo_correlativo", nullable = false)
    private Integer ultimoCorrelativo = 0;

    @Column(nullable = false)
    private Boolean activo = true;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getSedeId() { return sedeId; }
    public void setSedeId(Long sedeId) { this.sedeId = sedeId; }
    public TipoComprobante getTipo() { return tipo; }
    public void setTipo(TipoComprobante tipo) { this.tipo = tipo; }
    public String getSerie() { return serie; }
    public void setSerie(String serie) { this.serie = serie; }
    public Integer getUltimoCorrelativo() { return ultimoCorrelativo; }
    public void setUltimoCorrelativo(Integer ultimoCorrelativo) { this.ultimoCorrelativo = ultimoCorrelativo; }
    public Boolean getActivo() { return activo; }
    public void setActivo(Boolean activo) { this.activo = activo; }
}
