package com.loloyta.controller;

import com.loloyta.model.MesaRestaurante;
import com.loloyta.repository.MesaRestauranteRepository;
import com.loloyta.service.AutorizacionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@Controller
public class RestauranteVistaController {

    @Autowired
    private AutorizacionService autorizacionService;

    @Autowired
    private MesaRestauranteRepository mesaRepository;

    @GetMapping("/mesas")
    public String mesas() {
        autorizacionService.validarPermiso("MESAS_VER");
        return "mesas";
    }

    @GetMapping("/gestion-mesas")
    public String gestionMesas() {
        autorizacionService.validarPermiso("CARTA_VER");
        return "gestion-mesas";
    }

    @GetMapping("/mesa-atencion/{id}")
    public String atenderMesa(@PathVariable Long id, Model model) {
        autorizacionService.validarPermiso("MESAS_VER");

        MesaRestaurante mesa = mesaRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Mesa no encontrada"));

        model.addAttribute("mesaId", mesa.getId());
        model.addAttribute("mesaNombre", mesa.getNombre());
        model.addAttribute("mesaNumero", mesa.getNumero());

        return "mesa-dinamica";
    }
}