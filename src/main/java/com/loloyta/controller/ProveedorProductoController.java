package com.loloyta.controller;

import com.loloyta.model.ProveedorProducto;
import com.loloyta.service.AutorizacionService;
import com.loloyta.service.ProveedorProductoService;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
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

    @GetMapping
    public List<Map<String, Object>> listar(@PathVariable Long proveedorId) {
        autorizacionService.validarPermiso("PROVEEDORES_VER");
        return service.listarPorProveedor(proveedorId);
    }

    @PostMapping
    public ProveedorProducto guardar(@PathVariable Long proveedorId, @RequestBody Map<String, Object> cuerpo) {
        autorizacionService.validarPermiso("PROVEEDORES_VER");
        return service.guardar(
                proveedorId,
                aLong(cuerpo.get("id")),
                aLong(cuerpo.get("productoId")),
                cuerpo.get("precioReferencial") == null || cuerpo.get("precioReferencial").toString().isBlank()
                        ? null : new BigDecimal(cuerpo.get("precioReferencial").toString()),
                cuerpo.get("tiempoEntregaDias") == null || cuerpo.get("tiempoEntregaDias").toString().isBlank()
                        ? null : Integer.valueOf(cuerpo.get("tiempoEntregaDias").toString()),
                cuerpo.get("codigoProveedor") == null ? null : cuerpo.get("codigoProveedor").toString(),
                Boolean.valueOf(String.valueOf(cuerpo.get("preferido"))),
                cuerpo.get("activo") == null || Boolean.parseBoolean(String.valueOf(cuerpo.get("activo"))));
    }

    @DeleteMapping("/{id}")
    public Map<String, String> eliminar(@PathVariable Long proveedorId, @PathVariable Long id) {
        autorizacionService.validarPermiso("PROVEEDORES_VER");
        service.eliminar(id);
        return Map.of("mensaje", "Producto desvinculado del proveedor");
    }

    private static Long aLong(Object valor) {
        if (valor == null || valor.toString().isBlank()) return null;
        return Long.valueOf(valor.toString());
    }
}
