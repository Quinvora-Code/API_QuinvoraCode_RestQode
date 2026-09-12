package com.loloyta.controller;

import com.loloyta.dto.PaginaDto;
import com.loloyta.model.Reserva;
import com.loloyta.model.enums.EstadoReserva;
import com.loloyta.repository.SpPaginacionRepository;
import com.loloyta.service.AutorizacionService;
import com.loloyta.service.ReservaService;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.Map;

@RestController
@RequestMapping("/api/reservas")
public class ReservaController {

    private final ReservaService reservaService;
    private final SpPaginacionRepository spPaginacion;
    private final AutorizacionService autorizacionService;

    public ReservaController(ReservaService reservaService, SpPaginacionRepository spPaginacion, AutorizacionService autorizacionService) {
        this.reservaService = reservaService;
        this.spPaginacion = spPaginacion;
        this.autorizacionService = autorizacionService;
    }

    @GetMapping("/paginado")
    public PaginaDto<Map<String, Object>> paginado(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String desde,
            @RequestParam(required = false) String hasta,
            @RequestParam(required = false) String estado,
            @RequestParam(required = false) String busqueda) {
        autorizacionService.validarPermiso("RESERVAS_VER");
        return spPaginacion.paginar("sp_reservas_paginado", page, size,
                fecha(desde) == null ? null : fecha(desde).atStartOfDay(),
                fecha(hasta) == null ? null : fecha(hasta).atTime(23, 59, 59),
                SpPaginacionRepository.textoOpcional(estado),
                SpPaginacionRepository.textoOpcional(busqueda));
    }

    @PostMapping
    public Reserva guardar(@RequestBody Reserva datos) {
        autorizacionService.validarPermiso("RESERVAS_VER");
        return reservaService.guardar(datos);
    }

    @PatchMapping("/{id}/estado")
    public Reserva cambiarEstado(@PathVariable Long id, @RequestBody Map<String, String> cuerpo) {
        autorizacionService.validarPermiso("RESERVAS_VER");
        return reservaService.cambiarEstado(id, EstadoReserva.valueOf(cuerpo.get("estado")));
    }

    private static LocalDate fecha(String valor) {
        return valor == null || valor.isBlank() ? null : LocalDate.parse(valor);
    }
}
