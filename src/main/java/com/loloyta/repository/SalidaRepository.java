package com.loloyta.repository;

import com.loloyta.model.enums.EstadoDocumento;

import com.loloyta.model.Salida;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface SalidaRepository extends JpaRepository<Salida, Long> {

    Optional<Salida> findFirstByAlmacenesIdAndUsuarioIdAndEstadoOrderByIdDesc(Long almacenId, Long usuarioId, EstadoDocumento estado);
}
