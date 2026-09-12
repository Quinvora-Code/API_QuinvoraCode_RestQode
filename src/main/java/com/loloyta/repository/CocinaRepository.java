package com.loloyta.repository;

import com.loloyta.model.Cocina;
import com.loloyta.model.EstadoCocina;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface CocinaRepository extends JpaRepository<Cocina, Integer>, JpaSpecificationExecutor<Cocina> {

    List<Cocina> findByNumeroMesa(int numeroMesa);
    void deleteByNumeroMesa(int numeroMesa);

    /** Pedidos sin atender que ya superaron el umbral de espera. */
    @Query("SELECT COUNT(c) FROM Cocina c WHERE c.estado <> com.loloyta.model.EstadoCocina.LISTO "
            + "AND c.fechaEnvio IS NOT NULL AND c.fechaEnvio <= :limite")
    long contarUrgentes(@Param("limite") LocalDateTime limite);

    // ---- Migración de datos antiguos (columnas nuevas en registros ya existentes) ----

    @Modifying
    @Transactional
    @Query("UPDATE Cocina c SET c.estado = :estado WHERE c.estado IS NULL AND c.activo = :activo")
    int backfillEstado(@Param("estado") EstadoCocina estado, @Param("activo") boolean activo);

    @Modifying
    @Transactional
    @Query("UPDATE Cocina c SET c.fechaEnvio = :fecha WHERE c.fechaEnvio IS NULL")
    int backfillFechaEnvio(@Param("fecha") LocalDateTime fecha);
}
