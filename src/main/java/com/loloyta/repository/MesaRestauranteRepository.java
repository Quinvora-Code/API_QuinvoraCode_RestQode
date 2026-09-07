package com.loloyta.repository;

import com.loloyta.model.MesaRestaurante;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MesaRestauranteRepository extends JpaRepository<MesaRestaurante, Long> {

    List<MesaRestaurante> findByActivoTrueOrderByNumeroAsc();
    
}