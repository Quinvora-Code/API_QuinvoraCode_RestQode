package com.loloyta.controller;

import com.loloyta.model.Cocina;
import com.loloyta.model.MesaRestaurante;
import com.loloyta.repository.CocinaRepository;
import com.loloyta.repository.MesaRestauranteRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/mesas-restaurante")
public class MesaRestauranteController {

    @Autowired
    private MesaRestauranteRepository mesaRepository;

    @Autowired
    private CocinaRepository cocinaRepository;

    @GetMapping
    public List<MesaRestaurante> listarMesas() {
        return mesaRepository.findByActivoTrueOrderByNumeroAsc();
    }

    @PostMapping
    public MesaRestaurante crearMesa(@RequestBody MesaRestaurante mesa) {
        int maxNumero = mesaRepository.findByActivoTrueOrderByNumeroAsc().stream()
                .mapToInt(MesaRestaurante::getNumero)
                .max().orElse(0);
        mesa.setNumero(maxNumero + 1);

        if (mesa.getNombre() == null || mesa.getNombre().isEmpty()) {
            mesa.setNombre("Mesa " + mesa.getNumero());
        }

        mesa.setPosicionX(10);
        mesa.setPosicionY(10);
        mesa.setActivo(true);
        return mesaRepository.save(mesa);
    }

    @PatchMapping("/{id}/posicion")
    public ResponseEntity<?> actualizarPosicion(@PathVariable Long id, @RequestBody Map<String, Integer> coordenadas) {
        MesaRestaurante mesa = mesaRepository.findById(id).orElseThrow();
        mesa.setPosicionX(coordenadas.get("x"));
        mesa.setPosicionY(coordenadas.get("y"));
        mesaRepository.save(mesa);
        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> eliminarMesa(@PathVariable Long id) {
        MesaRestaurante mesa = mesaRepository.findById(id).orElseThrow();
        mesa.setActivo(false);
        mesaRepository.save(mesa);
        return ResponseEntity.ok().build();
    }

    @PutMapping("/guardar-plano")
    public ResponseEntity<?> guardarPlano(@RequestBody List<MesaRestaurante> mesas) {
        for (MesaRestaurante m : mesas) {
            MesaRestaurante dbMesa = mesaRepository.findById(m.getId()).orElse(null);
            if (dbMesa != null) {
                dbMesa.setPosicionX(m.getPosicionX());
                dbMesa.setPosicionY(m.getPosicionY());
                if (m.getAncho() != null) dbMesa.setAncho(m.getAncho());
                if (m.getAlto() != null) dbMesa.setAlto(m.getAlto());
                mesaRepository.save(dbMesa);
            }
        }
        return ResponseEntity.ok().build();
    }

    @PostMapping("/migrar")
    @Transactional
    public ResponseEntity<?> migrarPedido(@RequestBody Map<String, Long> payload) {
        Long origenId = payload.get("mesaOrigenId");
        Long destinoId = payload.get("mesaDestinoId");

        MesaRestaurante mesaOrigen = mesaRepository.findById(origenId)
                .orElseThrow(() -> new RuntimeException("Mesa origen no encontrada"));

        MesaRestaurante mesaDestino = mesaRepository.findById(destinoId)
                .orElseThrow(() -> new RuntimeException("Mesa destino no encontrada"));

        List<Cocina> pedidosActivos = cocinaRepository.findByNumeroMesa(mesaOrigen.getNumero());

        for (Cocina pedido : pedidosActivos) {
            pedido.setNumeroMesa(mesaDestino.getNumero());
        }

        cocinaRepository.saveAll(pedidosActivos);

        return ResponseEntity.ok(Map.of("mensaje", "Migración exitosa"));
    }
}