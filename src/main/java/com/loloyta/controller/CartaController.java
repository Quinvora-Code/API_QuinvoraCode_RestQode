package com.loloyta.controller;

import com.loloyta.model.Carta;
import com.loloyta.repository.CartaRepository;
import com.loloyta.service.AutorizacionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Controller
@RequestMapping("/admin/carta")
public class CartaController {

    @Autowired
    private CartaRepository cartaRepository;
    
    @Autowired
    private AutorizacionService autorizacionService;

    @GetMapping("/carta")
    public String gestionCarta(Model model) {
        autorizacionService.validarPermiso("CARTA_VER");
        model.addAttribute("items", cartaRepository.findAll());
        model.addAttribute("tipos", Carta.TipoItem.values());
        model.addAttribute("nuevoItem", new Carta());
        return "carta";
    }

    @PostMapping
    public String guardarItem(@ModelAttribute Carta item) {
        autorizacionService.validarPermiso("CARTA_VER");
        cartaRepository.save(item);
        return "redirect:/admin/carta/carta";
    }

    @PostMapping("/toggle/{id}")
    public String toggleDisponibilidad(@PathVariable Long id) {
        autorizacionService.validarPermiso("CARTA_VER");
        cartaRepository.findById(id).ifPresent(item -> {
            item.setDisponible(!item.isDisponible());
            cartaRepository.save(item);
        });
        return "redirect:/admin/carta/carta";
    }

    @GetMapping("/editar/{id}")
    public String mostrarEditar(@PathVariable Long id, Model model) {
        autorizacionService.validarPermiso("CARTA_VER");
        Carta item = cartaRepository.findById(id).orElseThrow(() -> new IllegalArgumentException("ID no válido: " + id));
        model.addAttribute("nuevoItem", item);
        model.addAttribute("items", cartaRepository.findAll());
        model.addAttribute("tipos", Carta.TipoItem.values());
        return "carta";
    }

    @GetMapping("/eliminar/{id}")
    public String eliminarItem(@PathVariable Long id) {
        autorizacionService.validarPermiso("CARTA_VER");
        cartaRepository.deleteById(id);
        return "redirect:/admin/carta/carta";
    }

    @GetMapping("/disponibles")
    @ResponseBody
    public List<Carta> obtenerItemsDisponibles() {
        return cartaRepository.findByDisponibleTrue();
    }
}