package com.loloyta.controller;

import com.loloyta.dto.PaginaDto;
import com.loloyta.repository.SpPaginacionRepository;
import com.loloyta.service.AutorizacionService;
import com.loloyta.service.NotificacionService;
import com.loloyta.service.SesionService;
import jakarta.servlet.http.HttpSession;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** Auditoria de cambios, sesiones activas y notificaciones. */
@RestController
@RequestMapping("/api")
public class SistemaController {

    private final SpPaginacionRepository spPaginacion;
    private final JdbcTemplate jdbcTemplate;
    private final SesionService sesionService;
    private final NotificacionService notificacionService;
    private final AutorizacionService autorizacionService;

    public SistemaController(SpPaginacionRepository spPaginacion, JdbcTemplate jdbcTemplate, SesionService sesionService,
                             NotificacionService notificacionService, AutorizacionService autorizacionService) {
        this.spPaginacion = spPaginacion;
        this.jdbcTemplate = jdbcTemplate;
        this.sesionService = sesionService;
        this.notificacionService = notificacionService;
        this.autorizacionService = autorizacionService;
    }

    // ---------------- auditoria ----------------

    @GetMapping("/auditoria/paginado")
    public PaginaDto<Map<String, Object>> auditoria(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String desde,
            @RequestParam(required = false) String hasta,
            @RequestParam(required = false) String accion,
            @RequestParam(required = false) String busqueda) {
        autorizacionService.validarPermiso("AUDITORIA_VER");
        return spPaginacion.paginar("sp_auditoria_paginado", page, size,
                fecha(desde) == null ? null : fecha(desde).atStartOfDay(),
                fecha(hasta) == null ? null : fecha(hasta).atTime(23, 59, 59),
                SpPaginacionRepository.textoOpcional(accion),
                SpPaginacionRepository.textoOpcional(busqueda));
    }

    @GetMapping("/auditoria/{id}")
    public Map<String, Object> auditoriaDetalle(@PathVariable Long id) {
        autorizacionService.validarPermiso("AUDITORIA_VER");
        List<Map<String, Object>> filas = jdbcTemplate.queryForList(
                "SELECT a.id, a.tabla, a.entidad, a.registro_id AS registroId, a.accion, a.usuario_id AS usuarioId, " +
                "LTRIM(RTRIM(CONCAT(ISNULL(u.nombre, N''), N' ', ISNULL(u.apellido, N'')))) AS usuarioNombre, " +
                "a.campos_modificados AS camposModificados, a.datos_anteriores AS datosAnteriores, " +
                "a.datos_nuevos AS datosNuevos, a.ip, a.fecha " +
                "FROM dbo.auditoria_log a LEFT JOIN dbo.usuarios u ON u.id = a.usuario_id WHERE a.id = ?", id);
        if (filas.isEmpty()) throw new IllegalStateException("El registro de auditoria no existe.");
        Map<String, Object> registro = filas.get(0);
        // DATETIME2 llega como Timestamp: se entrega como fecha local ISO, igual que los listados
        registro.computeIfPresent("fecha", (campo, valor) ->
                valor instanceof java.sql.Timestamp marca ? marca.toLocalDateTime() : valor);
        return registro;
    }

    // ---------------- sesiones ----------------

    @GetMapping("/sesiones/activas")
    public List<Map<String, Object>> sesionesActivas(HttpSession sesion) {
        autorizacionService.validarPermiso("SESIONES_VER");
        return sesionService.activas(sesion.getId());
    }

    @PostMapping("/sesiones/{id}/cerrar")
    public Map<String, String> cerrarSesion(@PathVariable Long id, HttpSession sesion) {
        autorizacionService.validarPermiso("SESIONES_VER");
        sesionService.cerrarForzada(id, sesion.getId());
        return Map.of("mensaje", "Sesion cerrada");
    }

    @GetMapping("/sesiones/bloqueados")
    public List<Map<String, Object>> bloqueados() {
        autorizacionService.validarPermiso("SESIONES_VER");
        return sesionService.bloqueados();
    }

    @PostMapping("/sesiones/desbloquear/{usuarioId}")
    public Map<String, String> desbloquear(@PathVariable Long usuarioId) {
        autorizacionService.validarPermiso("SESIONES_VER");
        sesionService.desbloquear(usuarioId);
        return Map.of("mensaje", "Cuenta desbloqueada");
    }

    // ---------------- notificaciones ----------------

    @GetMapping("/notificaciones")
    public Map<String, Object> notificaciones() {
        return notificacionService.delUsuarioActual();
    }

    @PostMapping("/notificaciones/{id}/leida")
    public Map<String, String> marcarLeida(@PathVariable Long id) {
        notificacionService.marcarLeida(id);
        return Map.of("mensaje", "ok");
    }

    @PostMapping("/notificaciones/leer-todas")
    public Map<String, String> leerTodas() {
        notificacionService.marcarTodasLeidas();
        return Map.of("mensaje", "ok");
    }

    private static LocalDate fecha(String valor) {
        return valor == null || valor.isBlank() ? null : LocalDate.parse(valor);
    }
}
