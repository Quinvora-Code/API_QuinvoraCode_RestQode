package com.loloyta.controller;

import com.loloyta.model.enums.EstadoDocumento;

import java.util.*;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.loloyta.model.Salida;
import com.loloyta.model.DetalleSalida;
import com.loloyta.service.SalidaService;
import com.loloyta.repository.SalidaRepository;
import com.loloyta.repository.DetalleSalidaRepository;
import com.loloyta.service.AuthService;

@RestController
@RequestMapping("/api/salidas")
public class SalidaController {

    @Autowired
    private SalidaService salidaService;

    @Autowired
    private SalidaRepository salidaRepository;

    @Autowired
    private DetalleSalidaRepository detalleSalidaRepository;

    @Autowired
    private AuthService authService;

    @GetMapping
    public List<Salida> listar() {
        return salidaService.listar();
    }

    @PostMapping
    public Salida crear(@RequestBody Salida salida) {
        return salidaService.crear(salida);
    }

    @PutMapping("/{id}")
    public Salida actualizar(@PathVariable Long id, @RequestBody Salida salida) {
        return salidaService.actualizar(id, salida);
    }

    @DeleteMapping("/{id}")
    public void eliminar(@PathVariable Long id) {
        salidaService.eliminar(id);
    }

    @PatchMapping("/{id}/confirmar")
    public Salida confirmar(@PathVariable Long id) {
        return salidaService.confirmar(id);
    }

    @GetMapping("/borrador/almacen/{almacenId}")
    public ResponseEntity<?> obtenerBorradorPorAlmacen(@PathVariable Long almacenId) {
        Long usuarioId = authService.obtenerUsuarioAutenticado().getId();

        Optional<Salida> salidaPendiente = salidaRepository
                .findFirstByAlmacenesIdAndUsuarioIdAndEstadoOrderByIdDesc(almacenId, usuarioId, EstadoDocumento.PENDIENTE);

        if (salidaPendiente.isEmpty()) {
            return ResponseEntity.ok(Collections.emptyMap());
        }

        Salida salida = salidaPendiente.get();
        List<DetalleSalida> detalles = detalleSalidaRepository.findBySalidaId(salida.getId());

        Map<String, Object> respuesta = new HashMap<>();
        respuesta.put("id", salida.getId());
        respuesta.put("tipoDestino", salida.getTipoDestino());

        if (salida.getLocales() != null) {
            Map<String, Object> local = new HashMap<>();
            local.put("id", salida.getLocales().getId());
            respuesta.put("locales", local);
        }

        if (salida.getAlmacenDestino() != null) {
            Map<String, Object> almacenDestino = new HashMap<>();
            almacenDestino.put("id", salida.getAlmacenDestino().getId());
            respuesta.put("almacenDestino", almacenDestino);
        }

        List<Map<String, Object>> items = new ArrayList<>();
        for (DetalleSalida d : detalles) {
            Map<String, Object> item = new HashMap<>();
            item.put("productoId", d.getProducto().getId());
            item.put("cantidadDespacho", d.getCantidadDespacho());

            if (d.getLote() != null) {
                Map<String, Object> lote = new HashMap<>();
                lote.put("loteId", d.getLote().getLoteId());
                lote.put("codigoLote", d.getLote().getCodigoLote());
                lote.put("cantidadDisponible", d.getLote().getCantidadDisponible());
                item.put("lote", lote);
            }
            items.add(item);
        }
        respuesta.put("detalles", items);

        return ResponseEntity.ok(respuesta);
    }
}