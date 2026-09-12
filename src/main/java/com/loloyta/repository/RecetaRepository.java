package com.loloyta.repository;

import com.loloyta.model.Receta;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface RecetaRepository extends JpaRepository<Receta, Long> {
    Optional<Receta> findByCartaId(Long cartaId);
}
