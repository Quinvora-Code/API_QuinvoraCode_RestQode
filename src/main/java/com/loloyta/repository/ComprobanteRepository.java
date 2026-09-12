package com.loloyta.repository;

import com.loloyta.model.Comprobante;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ComprobanteRepository extends JpaRepository<Comprobante, Long> {
    List<Comprobante> findByPedidoIdOrderByIdDesc(Long pedidoId);
}
