package com.loloyta.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.loloyta.model.Stock;

public interface StockRepository extends JpaRepository<Stock, Long> {

    Optional<Stock> findByAlmacenesIdAndProductoId(Long almacenId, Long productoId);

    List<Stock> findByAlmacenesId(Long almacenId);

    /** Productos que tienen asignado este proveedor en Inventario Actual. */
    @Query("SELECT s FROM Stock s " +
            "WHERE s.proveedor.id = :proveedorId " +
            "AND (:almacenId IS NULL OR s.almacenes.id = :almacenId) " +
            "ORDER BY s.producto.nombre ASC")
    List<Stock> findPorProveedor(@Param("proveedorId") Long proveedorId,
                                 @Param("almacenId") Long almacenId);

    List<Stock> findByProductoId(Long productoId);
    
    void deleteByAlmacenesIdAndProductoId(Long almacenId, Long productoId);

    @Query("SELECT COALESCE(SUM(s.cantidad * COALESCE(s.producto.precioActual, 0)), 0) FROM Stock s WHERE s.almacenes.id = :almacenId")
    java.math.BigDecimal calcularValorTotalPorAlmacen(@Param("almacenId") Long almacenId);

    // El minimo del almacen (politica de reposicion) manda sobre el del producto
    @Query("SELECT s FROM Stock s WHERE s.cantidad IS NOT NULL AND s.producto.activo = true " +
           "AND COALESCE(s.stockMinimo, s.producto.stockMinimo) IS NOT NULL " +
           "AND s.cantidad < COALESCE(s.stockMinimo, s.producto.stockMinimo)")
    List<Stock> findByStockBajo();

    @Query("SELECT s FROM Stock s WHERE s.cantidad IS NOT NULL AND s.producto.activo = true " +
           "AND COALESCE(s.stockMinimo, s.producto.stockMinimo) IS NOT NULL " +
           "AND s.cantidad < COALESCE(s.stockMinimo, s.producto.stockMinimo) AND s.almacenes.id = :almacenId")
    List<Stock> findByStockBajoPorAlmacen(@Param("almacenId") Long almacenId);
}