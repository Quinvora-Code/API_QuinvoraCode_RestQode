package com.loloyta.repository;

import com.loloyta.model.ConversionUnidad;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ConversionUnidadRepository extends JpaRepository<ConversionUnidad, Long> {
    Optional<ConversionUnidad> findFirstByUnidadOrigenIdAndUnidadDestinoIdAndProductoId(Long origenId, Long destinoId, Long productoId);
    Optional<ConversionUnidad> findFirstByUnidadOrigenIdAndUnidadDestinoIdAndProductoIdIsNull(Long origenId, Long destinoId);
    List<ConversionUnidad> findAllByOrderByIdAsc();
}
