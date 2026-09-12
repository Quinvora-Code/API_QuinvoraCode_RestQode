package com.loloyta.service.impl;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import com.loloyta.model.Area;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.loloyta.model.Locales;
import com.loloyta.repository.LocalesRepository;
import com.loloyta.service.LocalesService;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LocalesServiceImpl implements LocalesService {

    @org.springframework.beans.factory.annotation.Autowired
    private com.loloyta.service.ConfiguracionService configuracionService;

    @Autowired
    private LocalesRepository localesRepository;

    @Override
    public List<Locales> listarLocales() {
        return localesRepository.findAll();
    }

    @Override
    public Optional<Locales> obtenerPorId(Long id) {
        return localesRepository.findById(id);
    }

    @Override
    public Locales guardarLocal(Locales local) {
        if (local.getSedeId() == null) {
            local.setSedeId(configuracionService.sedePrincipalId());
        }
        if (local.getFechaCreacion() == null) {
            local.setFechaCreacion(LocalDateTime.now());
        }

        if (local.getActivo() == null) {
            local.setActivo(true);
        }

        return localesRepository.save(local);
    }

    @Override
    @Transactional
    public Locales actualizarLocal(Long id, Locales localActualizado) {

        Locales local = localesRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Local no encontrado"));

        local.setNombre(localActualizado.getNombre());
        local.setUbicacion(localActualizado.getUbicacion());
        local.setActivo(localActualizado.getActivo());
        local.setAlmacen(localActualizado.getAlmacen());

        if (localActualizado.getTieneAreas() != null) {
            local.setTieneAreas(localActualizado.getTieneAreas());
        }

        local.getAreas().clear();
        if (localActualizado.getTieneAreas() != null && localActualizado.getTieneAreas() && localActualizado.getAreas() != null) {
            for (Area areaNueva : localActualizado.getAreas()) {
                areaNueva.setLocal(local);
                local.getAreas().add(areaNueva);
            }
        }

        return localesRepository.save(local);
    }

    @Override
    public void desactivarLocal(Long id) {

        Locales local = localesRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Local no encontrado"));

        local.setActivo(false);

        localesRepository.save(local);
    }
    
    @Override
    public List<Locales> listarPorAlmacen(Long almacenId) {
        return localesRepository.findByAlmacenId(almacenId);
    }
}