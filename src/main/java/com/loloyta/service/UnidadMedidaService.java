package com.loloyta.service;

import com.loloyta.model.ConversionUnidad;
import com.loloyta.model.UnidadMedida;
import com.loloyta.repository.ConversionUnidadRepository;
import com.loloyta.repository.UnidadMedidaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Optional;

@Service
public class UnidadMedidaService {

    private final UnidadMedidaRepository unidadRepository;
    private final ConversionUnidadRepository conversionRepository;

    public UnidadMedidaService(UnidadMedidaRepository unidadRepository, ConversionUnidadRepository conversionRepository) {
        this.unidadRepository = unidadRepository;
        this.conversionRepository = conversionRepository;
    }

    // ---------------- unidades ----------------

    public List<UnidadMedida> listar(boolean soloActivas) {
        return soloActivas ? unidadRepository.findByActivoTrueOrderByCodigoAsc() : unidadRepository.findAllByOrderByCodigoAsc();
    }

    public UnidadMedida obtener(Long id) {
        return unidadRepository.findById(id)
                .orElseThrow(() -> new IllegalStateException("La unidad de medida no existe."));
    }

    /** Busca una unidad por su codigo (KG, LTS...). Lanza un error claro si no esta registrada. */
    public UnidadMedida porCodigo(String codigo) {
        if (codigo == null || codigo.isBlank()) {
            throw new IllegalStateException("La unidad de medida es obligatoria.");
        }
        return unidadRepository.findByCodigoIgnoreCase(codigo.trim())
                .orElseThrow(() -> new IllegalStateException(
                        "La unidad \"" + codigo.trim() + "\" no esta registrada. Agregala en Unidades de medida."));
    }

    @Transactional
    public UnidadMedida guardar(UnidadMedida datos) {
        String codigo = datos.getCodigo() == null ? "" : datos.getCodigo().trim().toUpperCase();
        if (codigo.isEmpty() || datos.getNombre() == null || datos.getNombre().isBlank()) {
            throw new IllegalStateException("Codigo y nombre son obligatorios.");
        }

        boolean duplicado = datos.getId() == null
                ? unidadRepository.existsByCodigoIgnoreCase(codigo)
                : unidadRepository.existsByCodigoIgnoreCaseAndIdNot(codigo, datos.getId());
        if (duplicado) {
            throw new IllegalStateException("Ya existe una unidad con el codigo " + codigo + ".");
        }

        UnidadMedida unidad = datos.getId() == null ? new UnidadMedida() : obtener(datos.getId());
        unidad.setCodigo(codigo);
        unidad.setNombre(datos.getNombre().trim());
        unidad.setTipo(datos.getTipo());
        unidad.setActivo(datos.getActivo() == null || datos.getActivo());
        return unidadRepository.save(unidad);
    }

    // ---------------- conversiones ----------------

    public List<ConversionUnidad> listarConversiones() {
        return conversionRepository.findAllByOrderByIdAsc();
    }

    @Transactional
    public ConversionUnidad guardarConversion(Long id, Long origenId, Long destinoId, BigDecimal factor, Long productoId) {
        if (origenId == null || destinoId == null || origenId.equals(destinoId)) {
            throw new IllegalStateException("Selecciona dos unidades distintas.");
        }
        if (factor == null || factor.signum() <= 0) {
            throw new IllegalStateException("El factor debe ser mayor a cero.");
        }

        ConversionUnidad conversion = id == null
                ? new ConversionUnidad()
                : conversionRepository.findById(id).orElseThrow(() -> new IllegalStateException("La conversion no existe."));

        conversion.setUnidadOrigen(obtener(origenId));
        conversion.setUnidadDestino(obtener(destinoId));
        conversion.setFactor(factor);
        conversion.setProductoId(productoId);
        return conversionRepository.save(conversion);
    }

    @Transactional
    public void eliminarConversion(Long id) {
        conversionRepository.deleteById(id);
    }

    /**
     * Convierte una cantidad entre unidades. Busca primero una regla propia del producto y
     * luego una general, en ambos sentidos (si existe KG -> G, tambien resuelve G -> KG).
     */
    public BigDecimal convertir(BigDecimal cantidad, Long origenId, Long destinoId, Long productoId) {
        if (cantidad == null) return BigDecimal.ZERO;
        if (origenId == null || destinoId == null || origenId.equals(destinoId)) return cantidad;

        Optional<BigDecimal> factor = factorDirecto(origenId, destinoId, productoId);
        if (factor.isPresent()) {
            return cantidad.multiply(factor.get());
        }

        Optional<BigDecimal> inverso = factorDirecto(destinoId, origenId, productoId);
        if (inverso.isPresent()) {
            return cantidad.divide(inverso.get(), 6, RoundingMode.HALF_UP);
        }

        throw new IllegalStateException("No hay conversion definida de " + obtener(origenId).getCodigo()
                + " a " + obtener(destinoId).getCodigo() + ".");
    }

    private Optional<BigDecimal> factorDirecto(Long origenId, Long destinoId, Long productoId) {
        if (productoId != null) {
            Optional<ConversionUnidad> propia = conversionRepository
                    .findFirstByUnidadOrigenIdAndUnidadDestinoIdAndProductoId(origenId, destinoId, productoId);
            if (propia.isPresent()) return propia.map(ConversionUnidad::getFactor);
        }
        return conversionRepository
                .findFirstByUnidadOrigenIdAndUnidadDestinoIdAndProductoIdIsNull(origenId, destinoId)
                .map(ConversionUnidad::getFactor);
    }
}
