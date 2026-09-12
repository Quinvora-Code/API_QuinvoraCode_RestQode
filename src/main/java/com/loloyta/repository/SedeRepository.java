package com.loloyta.repository;

import com.loloyta.model.Sede;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SedeRepository extends JpaRepository<Sede, Long> {
    List<Sede> findAllByOrderByNombreAsc();
}
