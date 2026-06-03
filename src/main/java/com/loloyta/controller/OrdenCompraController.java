package com.loloyta.controller;

import java.util.*;

import com.loloyta.model.DetalleOrdenCompra;
import com.loloyta.repository.DetalleOrdenCompraRepository;
import com.loloyta.repository.OrdenCompraRepository;
import com.loloyta.service.AuthService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.loloyta.model.OrdenCompra;
import com.loloyta.service.OrdenCompraService;

@RestController
@RequestMapping("/api/ordenes-compra")
public class OrdenCompraController {

    @Autowired
    private OrdenCompraService ordenCompraService;

    @Autowired
    private DetalleOrdenCompraRepository detalleRepository;

    @Autowired
    private AuthService authService;

    @Autowired
    private OrdenCompraRepository ordenCompraRepository;

    @GetMapping
    public List<OrdenCompra> listar() {
        return ordenCompraService.listar();
    }

    @GetMapping("/{id}")
    public OrdenCompra obtener(@PathVariable Long id) {
        return ordenCompraService.obtenerPorId(id).orElseThrow();
    }

    @PostMapping
    public OrdenCompra crear(@RequestBody OrdenCompra orden) {
        return ordenCompraService.crear(orden);
    }

    @PutMapping("/{id}")
    public OrdenCompra actualizar(@PathVariable Long id, @RequestBody OrdenCompra orden) {
        return ordenCompraService.actualizar(id, orden);
    }

    @PatchMapping("/{id}/estado")
    public OrdenCompra cambiarEstado(@PathVariable Long id, @RequestParam String estado) {
        return ordenCompraService.cambiarEstado(id, estado);
    }

    @DeleteMapping("/{id}")
    public void eliminar(@PathVariable Long id) {
        ordenCompraService.eliminar(id);
    }

    @GetMapping("/borrador/almacen/{almacenId}")
    public ResponseEntity<?> obtenerBorradorPorAlmacen(@PathVariable Long almacenId) {
        Long usuarioId = authService.obtenerUsuarioAutenticado().getId();

        Optional<OrdenCompra> ordenPendiente = ordenCompraRepository
                .findFirstByAlmacenesIdAndUsuarioIdAndEstadoOrderByIdDesc(almacenId, usuarioId, "PENDIENTE");

        if (ordenPendiente.isEmpty()) {
            return ResponseEntity.ok(Collections.emptyMap());
        }

        OrdenCompra orden = ordenPendiente.get();
        List<DetalleOrdenCompra> detalles = detalleRepository.findByOrdenCompraId(orden.getId());


        Map<String, Object> respuesta = new HashMap<>();
        respuesta.put("ordenId", orden.getId());

        List<Map<String, Object>> items = new ArrayList<>();
        for (DetalleOrdenCompra d : detalles) {
            Map<String, Object> item = new HashMap<>();
            item.put("productoId", d.getProducto().getId());
            item.put("cantidad", d.getCantidad());
            item.put("precioUnitario", d.getPrecioUnitario());
            item.put("metodoPago", d.getMetodoPago());
            items.add(item);
        }
        respuesta.put("detalles", items);

        return ResponseEntity.ok(respuesta);
    }

    @GetMapping("/ultima-confirmada/almacen/{almacenId}")
    public ResponseEntity<?> obtenerUltimaOrdenConfirmada(@PathVariable Long almacenId) {

        // Buscamos la última orden que esté CONFIRMADA
        Optional<OrdenCompra> ultimaOrden = ordenCompraRepository
                .findFirstByAlmacenesIdAndEstadoOrderByIdDesc(almacenId, "CONFIRMADA");

        // Si no hay ninguna orden confirmada, devolvemos un 204 No Content
        if (ultimaOrden.isEmpty()) {
            return ResponseEntity.noContent().build();
        }

        OrdenCompra orden = ultimaOrden.get();
        List<DetalleOrdenCompra> detalles = detalleRepository.findByOrdenCompraId(orden.getId());

        Map<String, Object> respuesta = new HashMap<>();
        respuesta.put("id", orden.getId());

        List<Map<String, Object>> items = new ArrayList<>();
        for (DetalleOrdenCompra d : detalles) {
            Map<String, Object> item = new HashMap<>();
            item.put("productoId", d.getProducto().getId());
            item.put("cantidad", d.getCantidad());
            item.put("precioUnitario", d.getPrecioUnitario());
            item.put("metodoPago", d.getMetodoPago());
            items.add(item);
        }
        respuesta.put("detalles", items);

        return ResponseEntity.ok(respuesta);
    }
}