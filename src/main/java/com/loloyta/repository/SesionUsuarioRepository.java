package com.loloyta.repository;

import com.loloyta.model.SesionUsuario;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SesionUsuarioRepository extends JpaRepository<SesionUsuario, Long> {
    Optional<SesionUsuario> findFirstBySessionIdAndActivaTrueOrderByIdDesc(String sessionId);
    List<SesionUsuario> findByActivaTrueOrderByUltimaActividadDesc();
}
