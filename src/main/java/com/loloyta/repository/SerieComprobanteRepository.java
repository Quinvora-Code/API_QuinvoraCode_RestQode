package com.loloyta.repository;

import com.loloyta.model.SerieComprobante;
import com.loloyta.model.enums.TipoComprobante;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;
import java.util.List;

public interface SerieComprobanteRepository extends JpaRepository<SerieComprobante, Long> {

    /**
     * Bloquea la fila de la serie hasta que termine la transaccion: dos cobros simultaneos
     * nunca obtienen el mismo correlativo.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM SerieComprobante s WHERE s.sedeId = :sedeId AND s.tipo = :tipo AND s.activo = true ORDER BY s.id")
    List<SerieComprobante> bloquearSeriesActivas(@Param("sedeId") Long sedeId, @Param("tipo") TipoComprobante tipo);

    List<SerieComprobante> findAllByOrderBySedeIdAscTipoAscSerieAsc();
}
