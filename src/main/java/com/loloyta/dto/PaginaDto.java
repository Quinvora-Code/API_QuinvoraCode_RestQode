package com.loloyta.dto;

import java.util.List;

/**
 * Respuesta estandar de cualquier listado paginado que viene de un procedimiento
 * almacenado. Mantiene los mismos nombres de campo que usa el paginador del front
 * (tabla-paginada.js), para que todas las vistas consuman la misma estructura.
 */
public class PaginaDto<T> {

    private List<T> content;
    private int page;
    private int size;
    private long totalElements;
    private int totalPages;

    public PaginaDto() {
    }

    public PaginaDto(List<T> content, int page, int size, long totalElements) {
        this.content = content;
        this.page = page;
        this.size = size;
        this.totalElements = totalElements;
        this.totalPages = (size <= 0) ? 0 : (int) Math.ceil((double) totalElements / size);
    }

    public List<T> getContent() { return content; }
    public void setContent(List<T> content) { this.content = content; }

    public int getPage() { return page; }
    public void setPage(int page) { this.page = page; }

    public int getSize() { return size; }
    public void setSize(int size) { this.size = size; }

    public long getTotalElements() { return totalElements; }
    public void setTotalElements(long totalElements) { this.totalElements = totalElements; }

    public int getTotalPages() { return totalPages; }
    public void setTotalPages(int totalPages) { this.totalPages = totalPages; }

    /** Numero de pagina mostrado al usuario (base 1). */
    public int getPaginaActual() { return page + 1; }

    public boolean isFirst() { return page <= 0; }

    public boolean isLast() { return totalPages == 0 || page >= totalPages - 1; }
}
