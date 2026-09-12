package com.loloyta.repository;

import com.loloyta.model.UnidadMedida;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UnidadMedidaRepository extends JpaRepository<UnidadMedida, Long> {
    Optional<UnidadMedida> findByCodigoIgnoreCase(String codigo);
    List<UnidadMedida> findAllByOrderByCodigoAsc();
    List<UnidadMedida> findByActivoTrueOrderByCodigoAsc();
    boolean existsByCodigoIgnoreCaseAndIdNot(String codigo, Long id);
    boolean existsByCodigoIgnoreCase(String codigo);
}
