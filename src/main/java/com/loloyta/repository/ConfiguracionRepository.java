package com.loloyta.repository;

import com.loloyta.model.Configuracion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ConfiguracionRepository extends JpaRepository<Configuracion, String> {
    List<Configuracion> findAllByOrderByGrupoAscClaveAsc();
}
