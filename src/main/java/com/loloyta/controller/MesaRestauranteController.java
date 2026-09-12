package com.loloyta.controller;

import com.loloyta.model.MesaRestaurante;
import com.loloyta.repository.MesaRestauranteRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/mesas-restaurante")
public class MesaRestauranteController {

    @Autowired
    private MesaRestauranteRepository mesaRepository;

    @Autowired
    private com.loloyta.service.ConfiguracionService configuracionService;

    @Autowired
    private com.loloyta.service.PedidoService pedidoService;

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
        if (mesa.getSedeId() == null) {
            mesa.setSedeId(configuracionService.sedePrincipalId());
        }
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

    /** Cambia la cuenta abierta de una mesa a otra libre. */
    @PostMapping("/migrar")
    public ResponseEntity<?> migrarPedido(@RequestBody Map<String, Long> payload) {
        pedidoService.cambiarMesa(payload.get("mesaOrigenId"), payload.get("mesaDestinoId"));
        return ResponseEntity.ok(Map.of("mensaje", "Migracion exitosa"));
    }
}