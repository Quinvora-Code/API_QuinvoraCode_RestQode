package com.loloyta.repository;

import com.loloyta.model.EstadoCocina;
import com.loloyta.model.PedidoDetalle;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface PedidoDetalleRepository extends JpaRepository<PedidoDetalle, Long>, JpaSpecificationExecutor<PedidoDetalle> {

    List<PedidoDetalle> findByPedidoIdAndAnuladoFalseOrderByIdAsc(Long pedidoId);

    /** Comandas de cuentas abiertas que ya superaron el umbral de espera. */
    @Query("SELECT COUNT(d) FROM PedidoDetalle d " +
           "WHERE d.anulado = false " +
           "AND d.pedido.estado = com.loloyta.model.enums.EstadoPedido.ABIERTO " +
           "AND d.estadoCocina <> com.loloyta.model.EstadoCocina.LISTO " +
           "AND d.fechaEnvio IS NOT NULL AND d.fechaEnvio <= :limite")
    long contarUrgentes(@Param("limite") LocalDateTime limite);

    @Query("SELECT d FROM PedidoDetalle d " +
           "WHERE d.anulado = false " +
           "AND d.pedido.estado = com.loloyta.model.enums.EstadoPedido.ABIERTO " +
           "AND d.estadoCocina <> :listo " +
           "AND d.fechaEnvio IS NOT NULL AND d.fechaEnvio <= :limite")
    List<PedidoDetalle> buscarUrgentes(@Param("limite") LocalDateTime limite, @Param("listo") EstadoCocina listo);

    /** Platillos cobrados en un rango, con su cuenta y mesa ya cargadas (reporte PDF). */
    @Query("SELECT d FROM PedidoDetalle d JOIN FETCH d.pedido p LEFT JOIN FETCH p.mesa " +
           "WHERE d.anulado = false AND p.estado = com.loloyta.model.enums.EstadoPedido.CERRADO " +
           "AND p.fechaCierre BETWEEN :desde AND :hasta ORDER BY p.fechaCierre ASC, d.id ASC")
    List<PedidoDetalle> vendidosEntre(@Param("desde") LocalDateTime desde, @Param("hasta") LocalDateTime hasta);
}
