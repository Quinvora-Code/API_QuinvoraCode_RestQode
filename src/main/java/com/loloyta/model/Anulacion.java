package com.loloyta.model;

import com.loloyta.model.enums.TipoDocumentoAnulable;
import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * Registro de que un documento confirmado fue anulado.
 *
 * No reemplaza al documento ni a sus movimientos: estos se quedan donde
 * estaban, marcados como anulados. Esta fila dice quien lo anulo, cuando y
 * por que, que es lo que el historial no podria contar por si solo.
 */
@Entity
@Table(name = "anulaciones",
       uniqueConstraints = @UniqueConstraint(columnNames = {"documento_tipo", "documento_id"}))
public class Anulacion extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "documento_tipo", nullable = false, length = 20)
    private TipoDocumentoAnulable documentoTipo;

    @Column(name = "documento_id", nullable = false)
    private Long documentoId;

    @Column(nullable = false, length = 300)
    private String motivo;

    @Column(nullable = false)
    private LocalDateTime fecha;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id")
    private Usuario usuario;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public TipoDocumentoAnulable getDocumentoTipo() { return documentoTipo; }
    public void setDocumentoTipo(TipoDocumentoAnulable documentoTipo) { this.documentoTipo = documentoTipo; }

    public Long getDocumentoId() { return documentoId; }
    public void setDocumentoId(Long documentoId) { this.documentoId = documentoId; }

    public String getMotivo() { return motivo; }
    public void setMotivo(String motivo) { this.motivo = motivo; }

    public LocalDateTime getFecha() { return fecha; }
    public void setFecha(LocalDateTime fecha) { this.fecha = fecha; }

    public Usuario getUsuario() { return usuario; }
    public void setUsuario(Usuario usuario) { this.usuario = usuario; }
}
