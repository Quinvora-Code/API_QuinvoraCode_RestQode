package com.loloyta.controller;

import com.loloyta.dto.MovimientoDetalleDto;
import com.loloyta.dto.MovimientoResumenDto;
import com.loloyta.dto.ProductoGastoDto;
import com.loloyta.model.Movimiento;
import com.loloyta.service.MovimientoService;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class MovimientoControllerTest {

    @Test
    void shouldParseFiltersAndReturnPaginatedResumen() throws Exception {
        MovimientoController controller = new MovimientoController();
        StubMovimientoService service = new StubMovimientoService();

        Field serviceField = MovimientoController.class.getDeclaredField("service");
        serviceField.setAccessible(true);
        serviceField.set(controller, service);

        Page<MovimientoResumenDto> page = controller.resumen("INGRESO", "2026-06-01", "2026-06-30", 0, 10);

        assertNotNull(page);
        assertEquals("INGRESO", service.lastTipo);
        assertEquals(0, service.lastPage);
        assertEquals(10, service.lastSize);
        assertEquals(1, page.getTotalElements());
    }

    private static class StubMovimientoService implements MovimientoService {
        private String lastTipo;
        private int lastPage;
        private int lastSize;

        @Override
        public Page<MovimientoResumenDto> listarResumenFiltrado(String tipo,
                                                                 LocalDateTime fechaDesde,
                                                                 LocalDateTime fechaHasta,
                                                                 org.springframework.data.domain.Pageable pageable) {
            this.lastTipo = tipo;
            this.lastPage = pageable.getPageNumber();
            this.lastSize = pageable.getPageSize();

            return new PageImpl<>(
                    List.of(new MovimientoResumenDto(
                            "INGRESO",
                            LocalDateTime.of(2026, 6, 10, 10, 30),
                            "OC-1",
                            2,
                            new BigDecimal("50.00"),
                            "Carlos"
                    )),
                    PageRequest.of(pageable.getPageNumber(), pageable.getPageSize()),
                    1
            );
        }

        @Override
        public List<MovimientoResumenDto> listarResumen() {
            return List.of();
        }

        @Override
        public Page<ProductoGastoDto> listarGastosPorProducto(LocalDateTime fechaDesde,
                                                             LocalDateTime fechaHasta,
                                                             String productoNombre,
                                                             Long almacenId,
                                                             org.springframework.data.domain.Pageable pageable) {
            return Page.empty(pageable);
        }

        @Override
        public MovimientoDetalleDto obtenerDetallePorReferencia(String referencia) {
            return null;
        }

        @Override
        public Movimiento registrarIngreso(Long productoId, Long almacenId, BigDecimal cantidad, Long ordenId, Long usuarioId) {
            return null;
        }

        @Override
        public Movimiento registrarSalida(Long productoId, Long almacenId, BigDecimal cantidad, Long salidaId, Long usuarioId) {
            return null;
        }

        @Override
        public List<Movimiento> listar() {
            return List.of();
        }
    }
}
