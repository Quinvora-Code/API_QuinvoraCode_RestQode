package com.loloyta.service;

import com.loloyta.model.enums.TipoMovimiento;

import java.math.BigDecimal;

public interface StockLoteService {

    /** Devuelve el lote creado: la compra necesita recordar cual fue. */
    com.loloyta.model.StockLote crearLote(Long productoId, Long almacenId, BigDecimal cantidad, BigDecimal costoUnitario);

    void consumirLoteEspecifico(Long loteId, BigDecimal cantidad, TipoMovimiento tipoMovimiento, Long referenciaId);

    /** Descuenta primero de los lotes mas antiguos. Lanza error si no alcanza el stock. */
    void descontarFIFO(Long productoId, Long almacenId, BigDecimal cantidad, TipoMovimiento tipoMovimiento, Long referenciaId);

    /** Cantidad total disponible en lotes activos de un producto en un almacen. */
    BigDecimal disponibleEnLotes(Long productoId, Long almacenId);
}
