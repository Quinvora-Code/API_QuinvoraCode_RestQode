package com.loloyta.controller;

import java.util.List;
import java.util.Map;

import com.loloyta.dto.PaginaDto;
import com.loloyta.repository.SpPaginacionRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import com.loloyta.model.Locales;
import com.loloyta.service.LocalesService;

@RestController
@RequestMapping("/api/locales")
public class LocalesController {

    @Autowired
    private LocalesService localesService;

    @Autowired
    private SpPaginacionRepository spPaginacion;

    @GetMapping
    public List<Locales> listar() {
        return localesService.listarLocales();
    }

    /** Listado paginado desde sp_locales_paginado. */
    @GetMapping("/paginado")
    public PaginaDto<Map<String, Object>> paginado(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String busqueda) {

        return spPaginacion.paginar("sp_locales_paginado", page, size,
                SpPaginacionRepository.textoOpcional(busqueda));
    }

    @GetMapping("/{id}")
    public Locales obtener(@PathVariable Long id) {
        return localesService.obtenerPorId(id).orElseThrow();
    }

    @PostMapping
    public Locales crear(@RequestBody Locales local) {
        return localesService.guardarLocal(local);
    }

    @PutMapping("/{id}")
    public Locales actualizar(@PathVariable Long id, @RequestBody Locales local) {
        return localesService.actualizarLocal(id, local);
    }

    @DeleteMapping("/{id}")
    public void desactivar(@PathVariable Long id) {
        localesService.desactivarLocal(id);
    }
    
    @GetMapping("/almacen/{almacenId}")
    public List<Locales> listarPorAlmacen(@PathVariable Long almacenId) {
        return localesService.listarPorAlmacen(almacenId);
    }
}