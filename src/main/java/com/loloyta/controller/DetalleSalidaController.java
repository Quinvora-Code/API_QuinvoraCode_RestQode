package com.loloyta.controller;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import com.loloyta.model.DetalleSalida;
import com.loloyta.model.Salida;
import com.loloyta.repository.DetalleSalidaRepository;
import com.loloyta.repository.SalidaRepository;

@RestController
@RequestMapping("/api/detalle-salida")
public class DetalleSalidaController {

    @Autowired
    private DetalleSalidaRepository repository;


    @Autowired
    private SalidaRepository salidaRepository;

    @PostMapping
    public DetalleSalida guardar(@RequestBody DetalleSalida detalle) {
        return repository.save(detalle);
    }

    @DeleteMapping("/salida/{salidaId}")
    @Transactional
    public void eliminarPorSalida(@PathVariable Long salidaId) {
        repository.deleteBySalidaId(salidaId);
    }


    @PostMapping("/salida/{salidaId}/masivo")
    @Transactional
    public ResponseEntity<?> guardarDetallesMasivo(@PathVariable Long salidaId, @RequestBody List<DetalleSalida> detalles) {


        repository.deleteBySalidaId(salidaId);


        Salida salida = salidaRepository.findById(salidaId)
                .orElseThrow(() -> new RuntimeException("Salida no encontrada"));


        for (DetalleSalida d : detalles) {
            d.setSalida(salida);
            repository.save(d);
        }

        return ResponseEntity.ok().build();
    }
}