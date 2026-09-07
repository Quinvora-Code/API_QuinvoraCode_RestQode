package com.loloyta.repository;

import com.loloyta.model.Carta;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CartaRepository extends JpaRepository<Carta, Long> {
    List<Carta> findByDisponibleTrue();
    List<Carta> findByTipo(Carta.TipoItem tipo);
}