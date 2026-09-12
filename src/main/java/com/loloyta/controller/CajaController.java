package com.loloyta.controller;

import com.loloyta.dto.PaginaDto;
import com.loloyta.model.CajaMovimiento;
import com.loloyta.model.CajaTurno;
import com.loloyta.model.enums.TipoMovimientoCaja;
import com.loloyta.repository.SpPaginacionRepository;
import com.loloyta.service.AutorizacionService;
import com.loloyta.service.CajaService;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/caja")
public class CajaController {

    private final CajaService cajaService;
    private final SpPaginacionRepository spPaginacion;
    private final AutorizacionService autorizacionService;

    public CajaController(CajaService cajaService, SpPaginacionRepository spPaginacion, AutorizacionService autorizacionService) {
        this.cajaService = cajaService;
        this.spPaginacion = spPaginacion;
        this.autorizacionService = autorizacionService;
    }

    /** Turno abierto de la sede con su resumen, o {abierta:false}. Lo consulta tambien la mesa al cobrar. */
    @GetMapping("/actual")
    public Map<String, Object> actual() {
        return cajaService.turnoAbiertoSedePrincipal()
                .map(t -> {
                    Map<String, Object> r = new HashMap<>(cajaService.resumen(t.getId()));
                    r.put("abierta", true);
                    return r;
                })
                .orElseGet(() -> Map.of("abierta", false));
    }

    @PostMapping("/abrir")
    public CajaTurno abrir(@RequestBody Map<String, Object> cuerpo) {
        autorizacionService.validarPermiso("CAJA_VER");
        return cajaService.abrir(decimal(cuerpo.get("montoInicial")), texto(cuerpo.get("observacion")));
    }

    @PostMapping("/movimientos")
    public CajaMovimiento movimiento(@RequestBody Map<String, Object> cuerpo) {
        autorizacionService.validarPermiso("CAJA_VER");
        return cajaService.registrarMovimiento(
                cuerpo.get("tipo") == null ? null : TipoMovimientoCaja.valueOf(cuerpo.get("tipo").toString()),
                texto(cuerpo.get("concepto")),
                decimal(cuerpo.get("monto")));
    }

    @PostMapping("/cerrar")
    public Map<String, Object> cerrar(@RequestBody Map<String, Object> cuerpo) {
        autorizacionService.validarPermiso("CAJA_VER");
        CajaTurno turno = cajaService.cerrar(decimal(cuerpo.get("montoContado")), texto(cuerpo.get("observacion")));
        return cajaService.resumen(turno.getId());
    }

    @GetMapping("/turnos/{id}")
    public Map<String, Object> resumen(@PathVariable Long id) {
        autorizacionService.validarPermiso("CAJA_VER");
        return cajaService.resumen(id);
    }

    /** Historial de turnos desde sp_caja_turnos_paginado. */
    @GetMapping("/turnos")
    public PaginaDto<Map<String, Object>> turnos(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String desde,
            @RequestParam(required = false) String hasta) {
        autorizacionService.validarPermiso("CAJA_VER");
        return spPaginacion.paginar("sp_caja_turnos_paginado", page, size,
                fecha(desde) == null ? null : fecha(desde).atStartOfDay(),
                fecha(hasta) == null ? null : fecha(hasta).atTime(23, 59, 59));
    }

    private static BigDecimal decimal(Object valor) {
        if (valor == null || valor.toString().isBlank()) return null;
        try {
            return new BigDecimal(valor.toString());
        } catch (NumberFormatException e) {
            throw new IllegalStateException("Monto no valido: " + valor);
        }
    }

    private static String texto(Object valor) {
        return valor == null ? null : valor.toString();
    }

    private static LocalDate fecha(String valor) {
        if (valor == null || valor.isBlank()) return null;
        return LocalDate.parse(valor);
    }
}
