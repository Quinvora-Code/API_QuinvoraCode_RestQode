package com.loloyta.model.enums;


public enum TipoNotificacion {
    STOCK_BAJO,
    LOTE_POR_VENCER,
    PEDIDO_URGENTE,
    STOCK_RECETA_INSUFICIENTE,
    /** Productos que llegaron a su punto de reposicion: hay una compra por sugerir. */
    REPOSICION_SUGERIDA,
    /** Demasiadas ordenes de compra sin confirmar. */
    ORDENES_PENDIENTES,
    /** El gasto de salidas del dia se salio de lo normal. */
    GASTO_INUSUAL,
    /** Se registraron muchas mas salidas que un dia normal. */
    SALIDAS_INUSUALES,
    SISTEMA
}
