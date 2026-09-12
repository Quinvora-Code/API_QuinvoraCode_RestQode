package com.loloyta.service;

import com.loloyta.config.auditoria.UsuarioActual;
import com.loloyta.model.CajaMovimiento;
import com.loloyta.model.CajaTurno;
import com.loloyta.model.Usuario;
import com.loloyta.model.enums.EstadoCaja;
import com.loloyta.model.enums.MetodoPago;
import com.loloyta.model.enums.TipoMovimientoCaja;
import com.loloyta.repository.CajaMovimientoRepository;
import com.loloyta.repository.CajaTurnoRepository;
import com.loloyta.repository.PagoRepository;
import com.loloyta.repository.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class CajaService {

    private final CajaTurnoRepository turnoRepository;
    private final CajaMovimientoRepository movimientoRepository;
    private final PagoRepository pagoRepository;
    private final UsuarioRepository usuarioRepository;
    private final ConfiguracionService configuracionService;

    public CajaService(CajaTurnoRepository turnoRepository, CajaMovimientoRepository movimientoRepository,
                       PagoRepository pagoRepository, UsuarioRepository usuarioRepository,
                       ConfiguracionService configuracionService) {
        this.turnoRepository = turnoRepository;
        this.movimientoRepository = movimientoRepository;
        this.pagoRepository = pagoRepository;
        this.usuarioRepository = usuarioRepository;
        this.configuracionService = configuracionService;
    }

    public Optional<CajaTurno> turnoAbierto(Long sedeId) {
        return turnoRepository.findFirstBySedeIdAndEstadoOrderByIdDesc(sedeId, EstadoCaja.ABIERTA);
    }

    public Optional<CajaTurno> turnoAbiertoSedePrincipal() {
        return turnoAbierto(configuracionService.sedePrincipalId());
    }

    @Transactional
    public CajaTurno abrir(BigDecimal montoInicial, String observacion) {
        Long sedeId = configuracionService.sedePrincipalId();
        if (turnoAbierto(sedeId).isPresent()) {
            throw new IllegalStateException("Ya hay una caja abierta en esta sede. Cierrala antes de abrir otra.");
        }
        if (montoInicial == null || montoInicial.signum() < 0) {
            throw new IllegalStateException("El monto inicial no puede ser negativo.");
        }

        CajaTurno turno = new CajaTurno();
        turno.setSedeId(sedeId);
        turno.setUsuarioAperturaId(usuarioObligatorio());
        turno.setFechaApertura(LocalDateTime.now());
        turno.setMontoInicial(montoInicial);
        turno.setEstado(EstadoCaja.ABIERTA);
        turno.setObservacion(observacion);
        return turnoRepository.save(turno);
    }

    @Transactional
    public CajaMovimiento registrarMovimiento(TipoMovimientoCaja tipo, String concepto, BigDecimal monto) {
        CajaTurno turno = turnoAbiertoSedePrincipal()
                .orElseThrow(() -> new IllegalStateException("No hay una caja abierta."));
        if (tipo == null) throw new IllegalStateException("Indica si es ingreso o egreso.");
        if (concepto == null || concepto.trim().length() < 3) throw new IllegalStateException("Describe el concepto del movimiento.");
        if (monto == null || monto.signum() <= 0) throw new IllegalStateException("El monto debe ser mayor a cero.");

        if (tipo == TipoMovimientoCaja.EGRESO && monto.compareTo(efectivoEsperado(turno)) > 0) {
            throw new IllegalStateException("El egreso supera el efectivo disponible en caja.");
        }

        CajaMovimiento movimiento = new CajaMovimiento();
        movimiento.setCajaTurnoId(turno.getId());
        movimiento.setTipo(tipo);
        movimiento.setConcepto(concepto.trim());
        movimiento.setMonto(monto);
        movimiento.setUsuarioId(usuarioObligatorio());
        movimiento.setFecha(LocalDateTime.now());
        return movimientoRepository.save(movimiento);
    }

    /** Fondo inicial + cobros en efectivo + ingresos manuales - egresos. */
    public BigDecimal efectivoEsperado(CajaTurno turno) {
        return turno.getMontoInicial()
                .add(pagoRepository.sumarPorTurnoYMetodo(turno.getId(), MetodoPago.EFECTIVO))
                .add(movimientoRepository.sumarPorTipo(turno.getId(), TipoMovimientoCaja.INGRESO))
                .subtract(movimientoRepository.sumarPorTipo(turno.getId(), TipoMovimientoCaja.EGRESO));
    }

    @Transactional
    public CajaTurno cerrar(BigDecimal montoContado, String observacion) {
        CajaTurno turno = turnoAbiertoSedePrincipal()
                .orElseThrow(() -> new IllegalStateException("No hay una caja abierta para cerrar."));
        if (montoContado == null || montoContado.signum() < 0) {
            throw new IllegalStateException("Ingresa el efectivo contado.");
        }

        BigDecimal esperado = efectivoEsperado(turno);
        turno.setEfectivoEsperado(esperado);
        turno.setMontoContado(montoContado);
        turno.setDiferencia(montoContado.subtract(esperado));
        turno.setFechaCierre(LocalDateTime.now());
        turno.setUsuarioCierreId(usuarioObligatorio());
        turno.setEstado(EstadoCaja.CERRADA);
        if (observacion != null && !observacion.isBlank()) {
            turno.setObservacion(observacion.trim());
        }
        return turnoRepository.save(turno);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> resumen(Long turnoId) {
        CajaTurno turno = turnoRepository.findById(turnoId)
                .orElseThrow(() -> new IllegalStateException("El turno de caja no existe."));

        Map<String, Object> resumen = new LinkedHashMap<>();
        resumen.put("id", turno.getId());
        resumen.put("estado", turno.getEstado().name());
        resumen.put("fechaApertura", turno.getFechaApertura());
        resumen.put("fechaCierre", turno.getFechaCierre());
        resumen.put("usuarioApertura", nombreUsuario(turno.getUsuarioAperturaId()));
        resumen.put("usuarioCierre", nombreUsuario(turno.getUsuarioCierreId()));
        resumen.put("montoInicial", turno.getMontoInicial());
        resumen.put("efectivoEsperado", turno.getEstado() == EstadoCaja.ABIERTA ? efectivoEsperado(turno) : turno.getEfectivoEsperado());
        resumen.put("montoContado", turno.getMontoContado());
        resumen.put("diferencia", turno.getDiferencia());
        resumen.put("observacion", turno.getObservacion());
        resumen.put("ingresosManuales", movimientoRepository.sumarPorTipo(turno.getId(), TipoMovimientoCaja.INGRESO));
        resumen.put("egresosManuales", movimientoRepository.sumarPorTipo(turno.getId(), TipoMovimientoCaja.EGRESO));

        BigDecimal totalCobrado = BigDecimal.ZERO;
        List<Map<String, Object>> porMetodo = new ArrayList<>();
        for (Object[] fila : pagoRepository.resumenPorMetodo(turno.getId())) {
            BigDecimal monto = (BigDecimal) fila[1];
            totalCobrado = totalCobrado.add(monto);
            porMetodo.add(Map.of("metodo", ((MetodoPago) fila[0]).name(), "monto", monto, "operaciones", fila[2]));
        }
        resumen.put("porMetodo", porMetodo);
        resumen.put("totalCobrado", totalCobrado);

        resumen.put("movimientos", movimientoRepository.findByCajaTurnoIdOrderByFechaAsc(turno.getId()).stream().map(m -> {
            Map<String, Object> fila = new LinkedHashMap<>();
            fila.put("id", m.getId());
            fila.put("tipo", m.getTipo().name());
            fila.put("concepto", m.getConcepto());
            fila.put("monto", m.getMonto());
            fila.put("fecha", m.getFecha());
            fila.put("usuario", nombreUsuario(m.getUsuarioId()));
            return fila;
        }).toList());

        return resumen;
    }

    private Long usuarioObligatorio() {
        return UsuarioActual.id().orElseThrow(() -> new IllegalStateException("No hay una sesion activa."));
    }

    private String nombreUsuario(Long id) {
        if (id == null) return null;
        return usuarioRepository.findById(id)
                .map((Usuario u) -> (u.getNombre() + " " + u.getApellido()).trim())
                .orElse("Usuario " + id);
    }
}
