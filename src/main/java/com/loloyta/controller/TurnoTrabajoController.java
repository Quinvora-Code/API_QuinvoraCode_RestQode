package com.loloyta.controller;

import com.loloyta.dto.PaginaDto;
import com.loloyta.model.TurnoTrabajo;
import com.loloyta.repository.SpPaginacionRepository;
import com.loloyta.repository.UsuarioRepository;
import com.loloyta.service.AutorizacionService;
import com.loloyta.service.TurnoTrabajoService;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/turnos")
public class TurnoTrabajoController {

    private final TurnoTrabajoService turnoService;
    private final SpPaginacionRepository spPaginacion;
    private final UsuarioRepository usuarioRepository;
    private final AutorizacionService autorizacionService;

    public TurnoTrabajoController(TurnoTrabajoService turnoService, SpPaginacionRepository spPaginacion,
                                  UsuarioRepository usuarioRepository, AutorizacionService autorizacionService) {
        this.turnoService = turnoService;
        this.spPaginacion = spPaginacion;
        this.usuarioRepository = usuarioRepository;
        this.autorizacionService = autorizacionService;
    }

    /** Turnos con su productividad (cuentas atendidas y vendido) desde sp_turnos_paginado. */
    @GetMapping("/paginado")
    public PaginaDto<Map<String, Object>> paginado(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String desde,
            @RequestParam(required = false) String hasta,
            @RequestParam(required = false) Long usuarioId) {
        autorizacionService.validarPermiso("TURNOS_VER");
        return spPaginacion.paginar("sp_turnos_paginado", page, size,
                fecha(desde) == null ? null : fecha(desde).atStartOfDay(),
                fecha(hasta) == null ? null : fecha(hasta).atTime(23, 59, 59),
                SpPaginacionRepository.idOpcional(usuarioId));
    }

    /** Trabajadores activos para programar turnos. */
    @GetMapping("/personal")
    public List<Map<String, Object>> personal() {
        autorizacionService.validarPermiso("TURNOS_VER");
        return usuarioRepository.findAll().stream()
                .filter(u -> Boolean.TRUE.equals(u.getActivo()))
                .map(u -> {
                    Map<String, Object> fila = new LinkedHashMap<>();
                    fila.put("id", u.getId());
                    fila.put("nombre", (u.getNombre() + " " + u.getApellido()).trim());
                    fila.put("rol", u.getRol() != null ? u.getRol().getNombre() : null);
                    return fila;
                }).toList();
    }

    @PostMapping
    public TurnoTrabajo programar(@RequestBody TurnoTrabajo datos) {
        autorizacionService.validarPermiso("TURNOS_VER");
        return turnoService.programar(datos);
    }

    @PostMapping("/{id}/entrada")
    public TurnoTrabajo entrada(@PathVariable Long id) {
        autorizacionService.validarPermiso("TURNOS_VER");
        return turnoService.marcarEntrada(id);
    }

    @PostMapping("/{id}/salida")
    public TurnoTrabajo salida(@PathVariable Long id) {
        autorizacionService.validarPermiso("TURNOS_VER");
        return turnoService.marcarSalida(id);
    }

    @PostMapping("/{id}/ausente")
    public TurnoTrabajo ausente(@PathVariable Long id) {
        autorizacionService.validarPermiso("TURNOS_VER");
        return turnoService.marcarAusente(id);
    }

    private static LocalDate fecha(String valor) {
        return valor == null || valor.isBlank() ? null : LocalDate.parse(valor);
    }
}
