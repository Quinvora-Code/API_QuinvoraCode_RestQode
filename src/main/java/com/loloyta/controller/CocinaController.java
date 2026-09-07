package com.loloyta.controller;

import com.loloyta.model.Cocina;
import com.loloyta.service.CocinaService;
import com.loloyta.service.AutorizacionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Controller
public class CocinaController {

    @Autowired
    private CocinaService cocinaService;
    
    @Autowired
    private AutorizacionService autorizacionService;

    @Autowired
    private SimpMessagingTemplate template;

    @GetMapping("/cocina")
    public String mostrarCocina(Model model) {
        autorizacionService.validarPermiso("COCINA_VER");
        List<Cocina> pedidos = cocinaService.listarCocina();
        model.addAttribute("cocina", pedidos);
        return "cocina";
    }

    @GetMapping("/mesa/{num}/pedidos")
    @ResponseBody
    public List<Cocina> listarPorMesa(@PathVariable("num") int num) {
        return cocinaService.listarPorMesa(num);
    }

    @PutMapping("/cocina/{id}")
    @ResponseBody
    public Cocina actualizar(@PathVariable int id, @RequestBody Cocina cocina) {
        Cocina existingCocina = cocinaService.obtenerPedidoPorId(id);
        if (existingCocina != null) {
            existingCocina.setActivo(cocina.isActivo());
            Cocina updatedCocina = cocinaService.guardarPedido(existingCocina);
            template.convertAndSend("/topic/estadoCambiado", updatedCocina); 
            return updatedCocina;
        }
        return null; 
    }

    @PostMapping("/mesa/vaciarPedidos")
    @ResponseBody
    public String vaciarPedidosDeMesa(@RequestBody int numeroMesa) {
        cocinaService.eliminarPedidosPorMesa(numeroMesa);
        return "Mesa " + numeroMesa + " vaciada correctamente";
    }
}