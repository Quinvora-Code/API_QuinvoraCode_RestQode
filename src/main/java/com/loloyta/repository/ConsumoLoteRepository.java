package com.loloyta.repository;

import com.loloyta.model.enums.TipoMovimiento;

import com.loloyta.model.ConsumoLote;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ConsumoLoteRepository extends JpaRepository<ConsumoLote, Long> {

    List<ConsumoLote> findByTipoMovimientoAndReferenciaId(TipoMovimiento tipoMovimiento, Long referenciaId);

    List<ConsumoLote> findByTipoMovimiento(TipoMovimiento tipoMovimiento);
}