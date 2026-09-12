package com.loloyta.controller;

import com.loloyta.dto.ProveedorSunatDto;
import com.loloyta.model.Proveedor;
import com.loloyta.service.ProveedorService;
import com.loloyta.service.impl.SunatServiceImpl;
import com.loloyta.dto.PaginaDto;
import com.loloyta.repository.SpPaginacionRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/proveedores")
public class ProveedorController {

    private final ProveedorService proveedorService;

    @Autowired
    private SunatServiceImpl sunatService;

    @Autowired
    private SpPaginacionRepository spPaginacion;

    public ProveedorController(ProveedorService proveedorService) {
        this.proveedorService = proveedorService;
    }

    @GetMapping
    public List<Proveedor> listar() {
        return proveedorService.listar();
    }

    /** Listado paginado desde sp_proveedores_paginado. */
    @GetMapping("/paginado")
    public PaginaDto<Map<String, Object>> paginado(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String busqueda) {

        return spPaginacion.paginar("sp_proveedores_paginado", page, size,
                SpPaginacionRepository.textoOpcional(busqueda));
    }

    @GetMapping("/{id}")
    public Proveedor obtener(@PathVariable Long id) {
        return proveedorService.obtenerPorId(id)
                .orElseThrow(() -> new RuntimeException("Proveedor no encontrado"));
    }

    @PostMapping
    public Proveedor crear(@RequestBody Proveedor proveedor) {
        return proveedorService.guardar(proveedor);
    }

    @PutMapping("/{id}")
    public Proveedor actualizar(@PathVariable Long id, @RequestBody Proveedor proveedor) {
        return proveedorService.actualizar(id, proveedor);
    }

    @DeleteMapping("/{id}")
    public void eliminar(@PathVariable Long id) {
        proveedorService.eliminar(id);
    }

    @GetMapping("/consultar-ruc/{ruc}")
    public ResponseEntity<?> consultarRuc(@PathVariable String ruc) {
        if (ruc == null || !ruc.matches("\\d{11}")) {
            return ResponseEntity.badRequest().body("El RUC debe contener exactamente 11 números.");
        }

        try {
            ProveedorSunatDto datos = sunatService.consultarRuc(ruc);
            return ResponseEntity.ok(datos);
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }
}