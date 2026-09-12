package com.loloyta.controller;

import com.loloyta.dto.PaginaDto;
import com.loloyta.model.Cliente;
import com.loloyta.model.enums.TipoDocumento;
import com.loloyta.repository.ClienteRepository;
import com.loloyta.repository.SpPaginacionRepository;
import com.loloyta.service.AutorizacionService;
import com.loloyta.service.ClienteService;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/clientes")
public class ClienteController {

    private final ClienteService clienteService;
    private final ClienteRepository clienteRepository;
    private final SpPaginacionRepository spPaginacion;
    private final AutorizacionService autorizacionService;

    public ClienteController(ClienteService clienteService, ClienteRepository clienteRepository,
                             SpPaginacionRepository spPaginacion, AutorizacionService autorizacionService) {
        this.clienteService = clienteService;
        this.clienteRepository = clienteRepository;
        this.spPaginacion = spPaginacion;
        this.autorizacionService = autorizacionService;
    }

    @GetMapping("/paginado")
    public PaginaDto<Map<String, Object>> paginado(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String busqueda) {
        autorizacionService.validarPermiso("CLIENTES_VER");
        return spPaginacion.paginar("sp_clientes_paginado", page, size, SpPaginacionRepository.textoOpcional(busqueda));
    }

    /** Busqueda por documento al cobrar: devuelve {encontrado:false} si no existe. */
    @GetMapping("/buscar")
    public Map<String, Object> buscar(@RequestParam TipoDocumento tipo, @RequestParam String numero) {
        return clienteRepository.findByTipoDocumentoAndNumeroDocumento(tipo, numero.trim().toUpperCase())
                .<Map<String, Object>>map(c -> Map.of("encontrado", true, "cliente", c))
                .orElseGet(() -> Map.of("encontrado", false));
    }

    @PostMapping
    public Cliente guardar(@RequestBody Cliente datos) {
        autorizacionService.validarPermiso("CLIENTES_VER");
        return clienteService.guardar(datos);
    }

    @GetMapping("/{id}")
    public Cliente obtener(@PathVariable Long id) {
        return clienteService.obtener(id);
    }
}
