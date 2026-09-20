package com.loloyta.service;

import com.loloyta.config.auditoria.UsuarioActual;
import com.loloyta.model.Notificacion;
import com.loloyta.model.enums.NivelNotificacion;
import com.loloyta.model.enums.TipoNotificacion;
import com.loloyta.repository.NotificacionRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class NotificacionService {

    private final NotificacionRepository repository;
    private final JdbcTemplate jdbcTemplate;
    private final AutorizacionService autorizacionService;

    public NotificacionService(NotificacionRepository repository, JdbcTemplate jdbcTemplate, AutorizacionService autorizacionService) {
        this.repository = repository;
        this.jdbcTemplate = jdbcTemplate;
        this.autorizacionService = autorizacionService;
    }

    /**
     * Crea la alerta si no hay otra pendiente para la misma referencia; si ya existe,
     * actualiza su mensaje y nivel (por ejemplo, un stock que siguio bajando).
     */
    @Transactional
    public Notificacion avisar(TipoNotificacion tipo, NivelNotificacion nivel, String titulo, String mensaje,
                               String permiso, String referenciaTipo, Long referenciaId) {
        Optional<Notificacion> existente = referenciaId == null ? Optional.empty()
                : repository.findFirstByTipoAndReferenciaTipoAndReferenciaIdAndResueltaFalse(tipo, referenciaTipo, referenciaId);

        Notificacion notificacion = existente.orElseGet(() -> {
            Notificacion nueva = new Notificacion();
            nueva.setTipo(tipo);
            nueva.setReferenciaTipo(referenciaTipo);
            nueva.setReferenciaId(referenciaId);
            nueva.setPermisoRequerido(permiso);
            nueva.setFecha(LocalDateTime.now());
            return nueva;
        });

        boolean empeoro = existente.isPresent() && nivel.ordinal() > existente.get().getNivel().ordinal();
        notificacion.setNivel(nivel);
        notificacion.setTitulo(recortar(titulo, 150));
        notificacion.setMensaje(recortar(mensaje, 500));
        if (empeoro) {
            // Vuelve a aparecer como no leida si la situacion es mas grave
            notificacion.setFecha(LocalDateTime.now());
            jdbcTemplate.update("DELETE FROM notificacion_lectura WHERE notificacion_id = ?", notificacion.getId());
        }
        return repository.save(notificacion);
    }

    /** Marca resueltas las alertas de un tipo cuyas referencias ya no presentan el problema. */
    @Transactional
    public int resolverAusentes(TipoNotificacion tipo, Set<Long> referenciasVigentes) {
        int resueltas = 0;
        for (Notificacion n : repository.findByTipoAndResueltaFalse(tipo)) {
            if (n.getReferenciaId() == null || referenciasVigentes.contains(n.getReferenciaId())) continue;
            n.setResuelta(true);
            n.setFechaResolucion(LocalDateTime.now());
            repository.save(n);
            resueltas++;
        }
        return resueltas;
    }

    /** Alertas visibles para el usuario actual segun sus permisos, con su estado de lectura. */
    @Transactional(readOnly = true)
    public Map<String, Object> delUsuarioActual() {
        Long usuarioId = UsuarioActual.id().orElseThrow(() -> new IllegalStateException("No hay una sesion activa."));
        Set<Long> leidas = new HashSet<>(jdbcTemplate.queryForList(
                "SELECT notificacion_id FROM notificacion_lectura WHERE usuario_id = ?", Long.class, usuarioId));

        List<Map<String, Object>> items = new ArrayList<>();
        int noLeidas = 0;
        for (Notificacion n : repository.findTop100ByResueltaFalseOrFechaResolucionAfterOrderByFechaDesc(LocalDateTime.now().minusHours(24))) {
            if (n.getPermisoRequerido() != null && !autorizacionService.tienePermiso(n.getPermisoRequerido())) continue;
            // Las resueltas solo se muestran si el usuario aun no las habia visto
            boolean leida = leidas.contains(n.getId());
            if (Boolean.TRUE.equals(n.getResuelta()) && leida) continue;

            Map<String, Object> fila = new LinkedHashMap<>();
            fila.put("id", n.getId());
            fila.put("tipo", n.getTipo().name());
            fila.put("nivel", n.getNivel().name());
            fila.put("titulo", Boolean.TRUE.equals(n.getResuelta()) ? n.getTitulo() + " (resuelta)" : n.getTitulo());
            fila.put("mensaje", n.getMensaje());
            fila.put("referenciaTipo", n.getReferenciaTipo());
            fila.put("referenciaId", n.getReferenciaId());
            fila.put("fecha", n.getFecha());
            fila.put("leida", leida);
            fila.put("resuelta", n.getResuelta());
            items.add(fila);
            if (!leida && !Boolean.TRUE.equals(n.getResuelta())) noLeidas++;
        }
        return Map.of("noLeidas", noLeidas, "items", items);
    }

    @Transactional
    public void marcarLeida(Long notificacionId) {
        Long usuarioId = UsuarioActual.id().orElseThrow(() -> new IllegalStateException("No hay una sesion activa."));
        // Solo inserta si no la habia leido; UPDLOCK/HOLDLOCK evita duplicados con dos clics simultaneos
        jdbcTemplate.update(
                "INSERT INTO dbo.notificacion_lectura (notificacion_id, usuario_id, fecha_lectura) " +
                "SELECT ?, ?, ? WHERE NOT EXISTS (SELECT 1 FROM dbo.notificacion_lectura WITH (UPDLOCK, HOLDLOCK) " +
                "WHERE notificacion_id = ? AND usuario_id = ?)",
                notificacionId, usuarioId, Timestamp.valueOf(LocalDateTime.now()), notificacionId, usuarioId);
    }

    @Transactional
    public void marcarTodasLeidas() {
        Map<String, Object> actuales = delUsuarioActual();
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items = (List<Map<String, Object>>) actuales.get("items");
        items.forEach(i -> marcarLeida((Long) i.get("id")));
    }

    private static String recortar(String texto, int maximo) {
        return texto == null || texto.length() <= maximo ? texto : texto.substring(0, maximo - 1) + "…";
    }
}
