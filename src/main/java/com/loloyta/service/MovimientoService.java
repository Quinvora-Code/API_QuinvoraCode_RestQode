package com.loloyta.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import com.loloyta.dto.MovimientoDetalleDto;
import com.loloyta.dto.MovimientoResumenDto;
import com.loloyta.model.Movimiento;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import com.loloyta.dto.ProductoGastoDto;

public interface MovimientoService {

    List<Movimiento> listar();

    List<MovimientoResumenDto> listarResumen();

    Page<MovimientoResumenDto> listarResumenFiltrado(String tipo,
                                                     LocalDateTime fechaDesde,
                                                     LocalDateTime fechaHasta,
                                                     Pageable pageable);

    Page<ProductoGastoDto> listarGastosPorProducto(LocalDateTime fechaDesde,
                                                  LocalDateTime fechaHasta,
                                                  String productoNombre,
                                                  Long almacenId,
                                                  Pageable pageable);

    MovimientoDetalleDto obtenerDetallePorReferencia(String referencia);

    Movimiento registrarIngreso(Long productoId, Long almacenId, BigDecimal cantidad, Long ordenId, Long usuarioId);

    Movimiento registrarSalida(Long productoId, Long almacenId, BigDecimal cantidad, Long salidaId, Long usuarioId);
}