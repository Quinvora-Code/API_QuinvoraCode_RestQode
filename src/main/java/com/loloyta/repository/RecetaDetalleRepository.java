package com.loloyta.repository;

import com.loloyta.model.RecetaDetalle;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;

import java.util.List;

public interface RecetaDetalleRepository extends JpaRepository<RecetaDetalle, Long> {
    List<RecetaDetalle> findByRecetaIdOrderByIdAsc(Long recetaId);

    @Modifying
    void deleteByRecetaId(Long recetaId);
}
