package com.loloyta.controller;

import java.math.BigDecimal;

import com.loloyta.dto.PaginaDto;
import com.loloyta.model.Carta;
import com.loloyta.repository.CartaRepository;
import com.loloyta.repository.SpPaginacionRepository;
import com.loloyta.service.AutorizacionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/admin/carta")
public class CartaController {

    @Autowired
    private CartaRepository cartaRepository;

    @Autowired
    private AutorizacionService autorizacionService;

    @Autowired
    private SpPaginacionRepository spPaginacion;

    /** Vista (fragmento) de Menu y Carta. */
    @GetMapping("/carta")
    public String gestionCarta(Model model) {
        autorizacionService.validarPermiso("CARTA_VER");
        model.addAttribute("tipos", Carta.TipoItem.values());
        return "carta";
    }

    /** Listado paginado desde sp_carta_paginado. */
    @GetMapping("/paginado")
    @ResponseBody
    public PaginaDto<Map<String, Object>> paginado(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String busqueda,
            @RequestParam(required = false) String tipo) {

        autorizacionService.validarPermiso("CARTA_VER");
        return spPaginacion.paginar("sp_carta_paginado", page, size,
                SpPaginacionRepository.textoOpcional(busqueda),
                SpPaginacionRepository.textoOpcional(tipo));
    }

    /** Indicadores de la cabecera: totales por tipo y disponibilidad. */
    @GetMapping("/resumen")
    @ResponseBody
    public Map<String, Object> resumen() {
        autorizacionService.validarPermiso("CARTA_VER");

        List<Carta> items = cartaRepository.findAll();
        long disponibles = items.stream().filter(Carta::isDisponible).count();
        double precioPromedio = items.stream().map(Carta::getPrecio).filter(java.util.Objects::nonNull)
                .mapToDouble(BigDecimal::doubleValue).average().orElse(0);

        return Map.of(
                "total", items.size(),
                "disponibles", disponibles,
                "noDisponibles", items.size() - disponibles,
                "precioPromedio", precioPromedio,
                "platillos", contarPorTipo(items, Carta.TipoItem.PLATILLO),
                "bebidas", contarPorTipo(items, Carta.TipoItem.BEBIDA),
                "postres", contarPorTipo(items, Carta.TipoItem.POSTRE));
    }

    private long contarPorTipo(List<Carta> items, Carta.TipoItem tipo) {
        return items.stream().filter(i -> i.getTipo() == tipo).count();
    }

    @GetMapping("/item/{id}")
    @ResponseBody
    public Carta obtener(@PathVariable Long id) {
        autorizacionService.validarPermiso("CARTA_VER");
        return cartaRepository.findById(id).orElseThrow(() -> new IllegalStateException("El item no existe."));
    }

    @PostMapping("/guardar")
    @ResponseBody
    public Carta guardar(@RequestBody Carta item) {
        autorizacionService.validarPermiso("CARTA_VER");
        validar(item);

        if (item.getId() != null) {
            Carta existente = cartaRepository.findById(item.getId())
                    .orElseThrow(() -> new IllegalStateException("El item no existe."));
            existente.setNombre(item.getNombre().trim());
            existente.setTipo(item.getTipo());
            existente.setPrecio(item.getPrecio());
            existente.setDisponible(item.isDisponible());
            return cartaRepository.save(existente);
        }

        item.setNombre(item.getNombre().trim());
        return cartaRepository.save(item);
    }

    private void validar(Carta item) {
        if (item.getNombre() == null || item.getNombre().trim().length() < 2) {
            throw new IllegalStateException("El nombre debe tener al menos 2 caracteres.");
        }
        if (item.getTipo() == null) {
            throw new IllegalStateException("Selecciona el tipo del item.");
        }
        if (item.getPrecio() == null || item.getPrecio().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalStateException("El precio debe ser mayor a 0.");
        }
    }

    @PatchMapping("/toggle/{id}")
    @ResponseBody
    public Carta toggleDisponibilidad(@PathVariable Long id) {
        autorizacionService.validarPermiso("CARTA_VER");

        Carta item = cartaRepository.findById(id)
                .orElseThrow(() -> new IllegalStateException("El item no existe."));
        item.setDisponible(!item.isDisponible());
        return cartaRepository.save(item);
    }

    @DeleteMapping("/{id}")
    @ResponseBody
    public ResponseEntity<?> eliminarItem(@PathVariable Long id) {
        autorizacionService.validarPermiso("CARTA_VER");
        cartaRepository.deleteById(id);
        return ResponseEntity.ok(Map.of("mensaje", "Item eliminado"));
    }

    /** Usado por la vista de mesa para armar los botones de la carta. */
    @GetMapping("/disponibles")
    @ResponseBody
    public List<Carta> obtenerItemsDisponibles() {
        return cartaRepository.findByDisponibleTrue();
    }
}
