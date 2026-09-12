package com.loloyta.model;

/**
 * Estados por los que pasa un platillo en el KDS de cocina.
 * RECIBIDO   -> el mozo lo envió, cocina aún no lo toma.
 * PREPARANDO -> cocina lo está preparando.
 * LISTO      -> listo para servir (detiene el contador de espera).
 */
public enum EstadoCocina {
    RECIBIDO,
    PREPARANDO,
    LISTO
}
