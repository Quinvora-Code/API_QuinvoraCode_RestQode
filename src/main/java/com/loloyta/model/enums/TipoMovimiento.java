package com.loloyta.model.enums;

/** Naturaleza de un movimiento de inventario. */
public enum TipoMovimiento {
    /** Entrada por orden de compra. */
    INGRESO,
    /** Despacho hacia un local. */
    SALIDA,
    /** Paso de mercaderia entre dos almacenes. */
    TRASPASO,
    /** Perdida registrada. */
    MERMA,
    /** Consumo originado fuera del almacen (por ejemplo, recetas del restaurante). */
    CONSUMO,
    /** Correccion manual de inventario. */
    AJUSTE
}
