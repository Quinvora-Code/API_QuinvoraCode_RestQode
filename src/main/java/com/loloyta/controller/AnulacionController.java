package com.loloyta.controller;

import com.loloyta.dto.PaginaDto;
import com.loloyta.model.enums.TipoDocumentoAnulable;
import com.loloyta.service.AnulacionService;
import com.loloyta.service.AutorizacionService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/anulaciones")
public class AnulacionController {

    /** Quien se equivoca no deberia poder borrar su propio error. */
    private static final String PERMISO = "MOVIMIENTOS_ANULAR";

    private final AnulacionService service;
    private final AutorizacionService autorizacionService;

    public AnulacionController(AnulacionService service, AutorizacionService autorizacionService) {
        this.service = service;
        this.autorizacionService = autorizacionService;
    }

    /**
     * Documentos confirmados que todavia estan dentro del plazo para anular.
     * La lista es corta por definicion (solo lo reciente), asi que se pagina
     * en memoria para que la pantalla use la misma tabla que el resto.
     */
    @GetMapping("/anulables")
    public PaginaDto<Map<String, Object>> anulables(@RequestParam(required = false) String tipo,
                                                    @RequestParam(required = false) Long almacenId,
                                                    @RequestParam(defaultValue = "0") int page,
                                                    @RequestParam(defaultValue = "10") int size) {
        autorizacionService.validarPermiso(PERMISO);

        List<Map<String, Object>> todos = service.anulables(tipo, almacenId);
        int desde = Math.min(page * size, todos.size());
        int hasta = Math.min(desde + size, todos.size());

        return new PaginaDto<>(todos.subList(desde, hasta), page, size, todos.size());
    }

    @GetMapping("/historial")
    public List<Map<String, Object>> historial() {
        autorizacionService.validarPermiso(PERMISO);
        return service.historial();
    }

    @PostMapping
    public Map<String, Object> anular(@RequestBody Map<String, Object> cuerpo) {
        autorizacionService.validarPermiso(PERMISO);

        TipoDocumentoAnulable tipo;
        try {
            tipo = TipoDocumentoAnulable.valueOf(String.valueOf(cuerpo.get("documentoTipo")).toUpperCase());
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new IllegalStateException("Tipo de documento no valido.");
        }

        Object id = cuerpo.get("documentoId");
        if (id == null) {
            throw new IllegalStateException("Falta el documento a anular.");
        }

        return service.anular(tipo, Long.valueOf(id.toString()),
                cuerpo.get("motivo") == null ? null : cuerpo.get("motivo").toString());
    }
}
