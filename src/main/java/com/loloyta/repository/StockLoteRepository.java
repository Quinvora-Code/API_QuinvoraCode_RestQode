package com.loloyta.repository;

import java.math.BigDecimal;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.loloyta.model.StockLote;
public interface StockLoteRepository extends JpaRepository<StockLote, Long> {

    List<StockLote> findByProductoIdAndAlmacenIdAndCantidadDisponibleGreaterThanOrderByFechaIngresoAsc(
        Long productoId,
        Long almacenId,
        BigDecimal cantidad
    );
    
    @Query("SELECT COALESCE(SUM(l.cantidadDisponible), 0) FROM StockLote l WHERE l.producto.id = :productoId AND l.almacen.id = :almacenId AND l.cantidadDisponible > 0")
    BigDecimal sumarDisponible(@Param("productoId") Long productoId, @Param("almacenId") Long almacenId);

    @Query("SELECT SUM(l.cantidadDisponible * l.costoUnitario) FROM StockLote l WHERE l.producto.id = :productoId AND l.almacen.id = :almacenId AND l.cantidadDisponible > 0")
    BigDecimal calcularCostoRealStockPorProducto(@Param("productoId") Long productoId, @Param("almacenId") Long almacenId);
}
