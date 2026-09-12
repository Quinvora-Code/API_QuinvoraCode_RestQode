package com.loloyta.controller;

import com.loloyta.model.Configuracion;
import com.loloyta.model.Empresa;
import com.loloyta.model.Sede;
import com.loloyta.repository.EmpresaRepository;
import com.loloyta.repository.SedeRepository;
import com.loloyta.service.AutorizacionService;
import com.loloyta.service.ConfiguracionService;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** Empresa, sedes y parametros del sistema. */
@RestController
@RequestMapping("/api/configuracion")
public class ConfiguracionController {

    private final ConfiguracionService configuracionService;
    private final EmpresaRepository empresaRepository;
    private final SedeRepository sedeRepository;
    private final AutorizacionService autorizacionService;
    private final com.loloyta.service.ComprobanteService comprobanteService;

    public ConfiguracionController(ConfiguracionService configuracionService, EmpresaRepository empresaRepository,
                                   SedeRepository sedeRepository, AutorizacionService autorizacionService,
                                   com.loloyta.service.ComprobanteService comprobanteService) {
        this.configuracionService = configuracionService;
        this.empresaRepository = empresaRepository;
        this.sedeRepository = sedeRepository;
        this.autorizacionService = autorizacionService;
        this.comprobanteService = comprobanteService;
    }

    // ---------------- parametros ----------------

    @GetMapping("/parametros")
    public List<Configuracion> parametros() {
        autorizacionService.validarPermiso("CONFIGURACION_VER");
        return configuracionService.listar();
    }

    @PutMapping("/parametros/{clave}")
    public Configuracion actualizarParametro(@PathVariable String clave, @RequestBody Map<String, String> cuerpo) {
        autorizacionService.validarPermiso("CONFIGURACION_VER");
        return configuracionService.actualizar(clave, cuerpo.get("valor"));
    }

    /** Umbrales del panel de cocina: lo consume el KDS, no requiere permiso de configuracion. */
    @GetMapping("/kds")
    public Map<String, Integer> kds() {
        return Map.of(
                "minutosAlerta", configuracionService.entero(ConfiguracionService.KDS_MINUTOS_ALERTA, 15),
                "minutosCritico", configuracionService.entero(ConfiguracionService.KDS_MINUTOS_CRITICO, 30));
    }

    // ---------------- empresa ----------------

    @GetMapping("/empresa")
    public Empresa empresa() {
        return empresaRepository.findById(1L)
                .orElseThrow(() -> new IllegalStateException("No hay datos de empresa registrados."));
    }

    @PutMapping("/empresa")
    @Transactional
    public Empresa actualizarEmpresa(@RequestBody Empresa datos) {
        autorizacionService.validarPermiso("CONFIGURACION_VER");
        if (datos.getRazonSocial() == null || datos.getRazonSocial().isBlank()) {
            throw new IllegalStateException("La razon social es obligatoria.");
        }
        if (datos.getRuc() != null && !datos.getRuc().isBlank() && !datos.getRuc().trim().matches("\\d{11}")) {
            throw new IllegalStateException("El RUC debe tener 11 digitos.");
        }

        Empresa empresa = empresa();
        empresa.setRazonSocial(datos.getRazonSocial().trim());
        empresa.setNombreComercial(datos.getNombreComercial());
        empresa.setRuc(datos.getRuc() == null ? null : datos.getRuc().trim());
        empresa.setDireccion(datos.getDireccion());
        empresa.setTelefono(datos.getTelefono());
        empresa.setCorreo(datos.getCorreo());
        return empresaRepository.save(empresa);
    }

    // ---------------- sedes ----------------

    @GetMapping("/sedes")
    public List<Sede> sedes() {
        return sedeRepository.findAllByOrderByNombreAsc();
    }

    @PostMapping("/sedes")
    @Transactional
    public Sede guardarSede(@RequestBody Sede datos) {
        autorizacionService.validarPermiso("CONFIGURACION_VER");
        if (datos.getNombre() == null || datos.getNombre().isBlank()) {
            throw new IllegalStateException("El nombre de la sede es obligatorio.");
        }

        Sede sede = datos.getId() == null
                ? new Sede()
                : sedeRepository.findById(datos.getId()).orElseThrow(() -> new IllegalStateException("La sede no existe."));

        if (datos.getId() != null && Boolean.FALSE.equals(datos.getActivo())
                && datos.getId().equals(configuracionService.sedePrincipalId())) {
            throw new IllegalStateException("No se puede desactivar la sede principal.");
        }

        sede.setEmpresaId(1L);
        sede.setNombre(datos.getNombre().trim());
        sede.setDireccion(datos.getDireccion());
        sede.setTelefono(datos.getTelefono());
        sede.setActivo(datos.getActivo() == null || datos.getActivo());
        return sedeRepository.save(sede);
    }

    // ---------------- series de comprobante ----------------

    @GetMapping("/series")
    public List<com.loloyta.model.SerieComprobante> series() {
        autorizacionService.validarPermiso("CONFIGURACION_VER");
        return comprobanteService.series();
    }

    @PostMapping("/series")
    public com.loloyta.model.SerieComprobante guardarSerie(@RequestBody Map<String, Object> cuerpo) {
        autorizacionService.validarPermiso("CONFIGURACION_VER");
        return comprobanteService.guardarSerie(
                cuerpo.get("id") == null ? null : Long.valueOf(cuerpo.get("id").toString()),
                cuerpo.get("sedeId") == null ? null : Long.valueOf(cuerpo.get("sedeId").toString()),
                cuerpo.get("tipo") == null ? null : com.loloyta.model.enums.TipoComprobante.valueOf(cuerpo.get("tipo").toString()),
                cuerpo.get("serie") == null ? null : cuerpo.get("serie").toString(),
                cuerpo.get("activo") == null || Boolean.parseBoolean(cuerpo.get("activo").toString()));
    }
}
