package com.loloyta.controller;

import com.loloyta.dto.PaginaDto;
import com.loloyta.repository.SpPaginacionRepository;
import com.loloyta.service.AutorizacionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReporteYStockFiltrosControllerTest {

    @Mock
    private SpPaginacionRepository spPaginacionRepository;

    /** El reporte exige permiso; el simulado lo concede sin hacer nada. */
    @Mock
    private AutorizacionService autorizacionService;

    private StockController stockController;
    private ReporteController reporteController;

    @BeforeEach
    void setUp() {
        stockController = new StockController();
        reporteController = new ReporteController();
        ReflectionTestUtils.setField(stockController, "spPaginacion", spPaginacionRepository);
        ReflectionTestUtils.setField(reporteController, "spPaginacion", spPaginacionRepository);
        ReflectionTestUtils.setField(reporteController, "autorizacionService", autorizacionService);
    }

    @Test
    void auditoriaPaginada_debeFiltrarPorProveedorYSinProveedor() {
        PaginaDto<Map<String, Object>> esperado = new PaginaDto<>(List.of(), 0, 10, 0);
        when(spPaginacionRepository.paginar(
                anyString(), anyInt(), anyInt(), any(), any(), any(), any()))
                .thenReturn(esperado);

        stockController.auditoriaPaginada(7L, 0, 10, "", 3L, false);

        verify(spPaginacionRepository).paginar(
                anyString(), anyInt(), anyInt(), any(), any(), any(), any());
    }

    @Test
    void gastosPorProveedor_debeAceptarFiltrosDeFechaYProveedor() {
        PaginaDto<Map<String, Object>> esperado = new PaginaDto<>(List.of(), 0, 10, 0);
        when(spPaginacionRepository.paginar(
                anyString(), anyInt(), anyInt(), any(), any(), any(), any()))
                .thenReturn(esperado);

        ResponseEntity<?> response = reporteController.gastosPorProveedor(
                "2026-01-01",
                "2026-01-31",
                3L,
                "0",
                0,
                10
        );

        assertEquals(200, response.getStatusCode().value());
        verify(autorizacionService).validarPermiso("GASTOSPROVEEDORES_VER");
        verify(spPaginacionRepository).paginar(
                anyString(), anyInt(), anyInt(), any(), any(), any(), any());
    }
}
