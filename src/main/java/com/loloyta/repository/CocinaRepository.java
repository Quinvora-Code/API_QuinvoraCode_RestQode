package com.loloyta.repository;

import com.loloyta.model.Cocina;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CocinaRepository extends JpaRepository<Cocina, Integer> {
    List<Cocina> findByNumeroMesa(int numeroMesa);
    void deleteByNumeroMesa(int numeroMesa);
}