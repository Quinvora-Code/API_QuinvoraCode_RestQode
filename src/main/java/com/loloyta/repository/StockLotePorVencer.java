package com.loloyta.repository;

import com.loloyta.model.StockLote;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

/** Consulta de lotes con saldo cuya fecha de vencimiento esta cerca o ya paso. */
public interface StockLotePorVencer extends JpaRepository<StockLote, Long> {

    @Query("SELECT l FROM StockLote l JOIN FETCH l.producto JOIN FETCH l.almacen " +
           "WHERE l.cantidadDisponible > 0 AND l.fechaVencimiento IS NOT NULL AND l.fechaVencimiento <= :limite")
    List<StockLote> buscarPorVencer(@Param("limite") LocalDateTime limite);
}
