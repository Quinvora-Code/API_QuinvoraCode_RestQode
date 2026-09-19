package com.loloyta.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Propuesta de compra de un almacen, agrupada por proveedor.
 *
 * Es solo una propuesta: el sistema no crea ninguna orden. El usuario la revisa,
 * ajusta lo que quiera y decide si la lleva a la lista de compra.
 */
public record SugerenciaCompraDto(
        Long almacenId,
        String almacenNombre,
        LocalDateTime generadaEn,
        int diasCobertura,
        int diasHistorial,
        int productosRevisados,
        int lineas,
        BigDecimal total,
        List<GrupoProveedor> grupos,
        List<String> avisos) {

    /** Lo que habria que pedirle a un proveedor. */
    public record GrupoProveedor(
            Long proveedorId,
            String proveedorNombre,
            BigDecimal total,
            BigDecimal montoMinimoPedido,
            boolean alcanzaMinimo,
            List<Linea> items) {
    }

    /** Un producto sugerido, con los numeros que explican por que. */
    public record Linea(
            Long productoId,
            String productoNombre,
            String unidadMedida,
            BigDecimal stockActual,
            BigDecimal enCamino,
            BigDecimal consumoDiario,
            BigDecimal puntoReposicion,
            BigDecimal stockObjetivo,
            BigDecimal cantidadSugerida,
            BigDecimal precioUnitario,
            BigDecimal importe,
            Integer diasRestantes,
            boolean politicaManual,
            String justificacion,
            String aviso) {
    }
}
