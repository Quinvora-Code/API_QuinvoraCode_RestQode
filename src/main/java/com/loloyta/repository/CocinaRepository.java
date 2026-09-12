package com.loloyta.repository;

import com.loloyta.model.Cocina;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CocinaRepository extends JpaRepository<Cocina, Integer> {

    List<Cocina> findByNumeroMesa(int numeroMesa);
    void deleteByNumeroMesa(int numeroMesa);

    Page<Cocina> findByActivo(boolean activo, Pageable pageable);

    Page<Cocina> findByActivoAndNumeroMesa(boolean activo, int numeroMesa, Pageable pageable);

    @Modifying
    @Query("UPDATE Cocina c SET c.activo = :activo WHERE c.id IN :ids")
    void cambiarEstadoMasivo(@Param("ids") List<Integer> ids, @Param("activo") boolean activo);
}