package com.loloyta.controller;

import com.loloyta.model.enums.EstadoDocumento;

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

    @Autowired
    private com.loloyta.service.SugerenciaCompraService sugerenciaCompraService;

    @Autowired
    private com.loloyta.service.AutorizacionService autorizacionService;

    /**
     * Propone que comprar en un almacen segun el consumo real. Solo calcula: no crea
     * ninguna orden. El usuario revisa la propuesta y decide que lleva a su lista de compra.
     */
    @GetMapping("/sugerencia")
    public com.loloyta.dto.SugerenciaCompraDto sugerencia(@RequestParam Long almacenId) {
        autorizacionService.validarPermiso("ORDENES_VER");
        return sugerenciaCompraService.generar(almacenId);
    }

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
                .findFirstByAlmacenesIdAndUsuarioIdAndEstadoOrderByIdDesc(almacenId, usuarioId, EstadoDocumento.PENDIENTE);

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
            item.put("proveedorId", d.getProveedor() != null ? d.getProveedor().getId() : null);
            items.add(item);
        }
        respuesta.put("detalles", items);

        return ResponseEntity.ok(respuesta);
    }

    @GetMapping("/ultima-confirmada/almacen/{almacenId}")
    public ResponseEntity<?> obtenerUltimaOrdenConfirmada(@PathVariable Long almacenId) {

        Optional<OrdenCompra> ultimaOrden = ordenCompraRepository
                .findFirstByAlmacenesIdAndEstadoOrderByIdDesc(almacenId, EstadoDocumento.CONFIRMADA);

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
            item.put("proveedorId", d.getProveedor() != null ? d.getProveedor().getId() : null);
            items.add(item);
        }
        respuesta.put("detalles", items);

        return ResponseEntity.ok(respuesta);
    }
}