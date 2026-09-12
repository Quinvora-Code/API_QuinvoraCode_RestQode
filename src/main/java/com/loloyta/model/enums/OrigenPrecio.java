package com.loloyta.model.enums;

/** Por que cambio el precio de un producto. */
public enum OrigenPrecio {
    /** Edicion manual en el catalogo. */
    MANUAL,
    /** Precio de compra al confirmar una orden. */
    ORDEN_COMPRA,
    /** Registro inicial al adoptar el historial. */
    CARGA_INICIAL
}
