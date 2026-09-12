package com.loloyta.repository;

import com.loloyta.model.Pedido;
import com.loloyta.model.enums.EstadoPedido;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;

public interface PedidoRepository extends JpaRepository<Pedido, Long> {

    Optional<Pedido> findFirstByMesaIdAndEstadoOrderByIdDesc(Long mesaId, EstadoPedido estado);

    List<Pedido> findByEstadoAndMesaIsNotNull(EstadoPedido estado);

    /** Bloquea la cuenta mientras se cobra, para que dos cajeros no la cobren a la vez. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Pedido p WHERE p.id = :id")
    Optional<Pedido> bloquear(@Param("id") Long id);
}
