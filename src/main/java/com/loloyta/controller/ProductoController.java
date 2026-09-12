package com.loloyta.controller;

import com.loloyta.dto.PaginaDto;
import com.loloyta.model.Producto;
import com.loloyta.repository.SpPaginacionRepository;
import com.loloyta.service.AutorizacionService;
import com.loloyta.service.ProductoService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import jakarta.validation.Valid;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/productos")
public class ProductoController {

    private final ProductoService productoService;
    
    @Autowired
    private AutorizacionService autorizacionService;

    @Autowired
    private SpPaginacionRepository spPaginacion;

    @Autowired
    private com.loloyta.service.PrecioHistorialService precioHistorialService;

    public ProductoController(ProductoService productoService) {
        this.productoService = productoService;
    }

    @GetMapping
    public List<Producto> listar(){
    	autorizacionService.validarPermiso("PRODUCTOS_VER");
        return productoService.listar();
    }

    /** Listado paginado desde el procedimiento almacenado sp_productos_paginado. */
    @GetMapping("/paginado")
    public PaginaDto<Map<String, Object>> paginado(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String busqueda) {

        autorizacionService.validarPermiso("PRODUCTOS_VER");
        return spPaginacion.paginar("sp_productos_paginado", page, size,
                SpPaginacionRepository.textoOpcional(busqueda));
    }

    /**
     * Valida nombres duplicados contra toda la tabla. Antes se hacia en el navegador
     * recorriendo la lista completa; con el listado paginado esa lista ya no existe.
     */
    @GetMapping("/existe-nombre")
    public Map<String, Object> existeNombre(
            @RequestParam String nombre,
            @RequestParam(required = false) Long id) {

        autorizacionService.validarPermiso("PRODUCTOS_VER");
        return productoService.buscarDuplicadoPorNombre(nombre, id);
    }

    @GetMapping("/{id}/historial-precios")
    public List<com.loloyta.model.ProductoPrecioHistorial> historialPrecios(@PathVariable Long id) {
        autorizacionService.validarPermiso("PRODUCTOS_VER");
        return precioHistorialService.listar(id);
    }

    @GetMapping("/{id}")
    public Producto buscar(@PathVariable Long id){
        return productoService.buscarPorId(id);
    }

    @PostMapping("/create")
    public Producto guardar(@Valid @RequestBody Producto producto){
    	autorizacionService.validarPermiso("PRODUCTOS_EDITAR");
        return productoService.guardar(producto);
    }

    @PutMapping("/{id}")
    public Producto actualizar(@PathVariable Long id, @Valid @RequestBody Producto producto){
        return productoService.actualizar(id, producto);
    }

    @DeleteMapping("/{id}")
    public void eliminar(@PathVariable Long id){
        productoService.eliminar(id);
    }
    
    @PatchMapping("/{id}/toggle-activo")
    public Producto toggleActivo(@PathVariable Long id) {
        return productoService.toggleActivo(id);
    }

}
