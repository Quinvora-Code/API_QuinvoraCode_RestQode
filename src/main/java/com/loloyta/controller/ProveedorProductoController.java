package com.loloyta.controller;

import com.loloyta.service.AutorizacionService;
import com.loloyta.service.ProveedorProductoService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/proveedores/{proveedorId}/productos")
public class ProveedorProductoController {

    private final ProveedorProductoService service;
    private final AutorizacionService autorizacionService;

    public ProveedorProductoController(ProveedorProductoService service, AutorizacionService autorizacionService) {
        this.service = service;
        this.autorizacionService = autorizacionService;
    }

    /** Productos cuya ultima compra se le hizo a este proveedor. */
    @GetMapping
    public List<Map<String, Object>> listar(@PathVariable Long proveedorId,
                                            @RequestParam(required = false) Long almacenId) {
        autorizacionService.validarPermiso("PROVEEDORES_VER");
        return service.listarComprasPorProveedor(proveedorId, almacenId);
    }
}
