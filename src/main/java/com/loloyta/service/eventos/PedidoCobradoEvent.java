package com.loloyta.service.eventos;

/**
 * Se publica cuando se cobra una cuenta. Otros modulos reaccionan sin que el cobro los
 * conozca: por ejemplo, el descuento de insumos por receta. Si ese proceso falla, el
 * cobro ya quedo registrado y no se revierte.
 */
public record PedidoCobradoEvent(Long pedidoId, Long sedeId) {
}
