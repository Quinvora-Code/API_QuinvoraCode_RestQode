package com.loloyta.service;

import com.loloyta.model.Cocina;
import com.loloyta.model.EstadoCocina;
import com.loloyta.repository.CocinaRepository;
import jakarta.persistence.criteria.Predicate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
public class CocinaService {

    @Autowired
    private CocinaRepository cocinaRepository;

    public Cocina guardarPedido(Cocina cocina) {
        return cocinaRepository.save(cocina);
    }

    public List<Cocina> listarCocina() {
        return cocinaRepository.findAll();
    }

    public void eliminarPedido(int id) {
        cocinaRepository.deleteById(id);
    }

    public List<Cocina> listarPorMesa(int mesa) {
        return cocinaRepository.findByNumeroMesa(mesa);
    }

    public Cocina obtenerPedidoPorId(int id) {
        Optional<Cocina> pedido = cocinaRepository.findById(id);
        return pedido.orElse(null);
    }

    @Transactional
    public void eliminarPedidosPorMesa(int numeroMesa) {
        cocinaRepository.deleteByNumeroMesa(numeroMesa);
    }

    /**
     * Listado del KDS: filtra por estado, mesa y/o urgencia. Ordena por antigüedad
     * (el que más lleva esperando primero).
     */
    public Page<Cocina> listarKds(EstadoCocina estado, Integer numeroMesa, boolean soloUrgentes, int page, int size) {
        Sort orden = Sort.by(Sort.Order.asc("fechaEnvio"), Sort.Order.asc("id"));
        return cocinaRepository.findAll(
                filtroKds(estado, numeroMesa, soloUrgentes),
                PageRequest.of(page, size, orden));
    }

    public long contarUrgentes() {
        return cocinaRepository.contarUrgentes(limiteUrgencia());
    }

    private Specification<Cocina> filtroKds(EstadoCocina estado, Integer numeroMesa, boolean soloUrgentes) {
        return (root, query, cb) -> {
            List<Predicate> condiciones = new ArrayList<>();

            if (estado != null) {
                condiciones.add(cb.equal(root.get("estado"), estado));
            }
            if (numeroMesa != null && numeroMesa > 0) {
                condiciones.add(cb.equal(root.get("numeroMesa"), numeroMesa));
            }
            if (soloUrgentes) {
                condiciones.add(cb.notEqual(root.get("estado"), EstadoCocina.LISTO));
                condiciones.add(cb.isNotNull(root.get("fechaEnvio")));
                condiciones.add(cb.lessThanOrEqualTo(root.get("fechaEnvio"), limiteUrgencia()));
            }

            return cb.and(condiciones.toArray(new Predicate[0]));
        };
    }

    private LocalDateTime limiteUrgencia() {
        return LocalDateTime.now().minusMinutes(Cocina.MINUTOS_ALERTA);
    }

    /** Cambia el estado de varios pedidos a la vez y devuelve los registros actualizados. */
    @Transactional
    public List<Cocina> cambiarEstadoMasivo(List<Integer> ids, EstadoCocina estado) {
        if (ids == null || ids.isEmpty()) return List.of();

        List<Cocina> pedidos = cocinaRepository.findAllById(ids);
        pedidos.forEach(p -> p.setEstado(estado));
        return cocinaRepository.saveAll(pedidos);
    }

    @Transactional
    public Cocina cambiarEstado(int id, EstadoCocina estado) {
        Cocina pedido = obtenerPedidoPorId(id);
        if (pedido == null) return null;
        pedido.setEstado(estado);
        return cocinaRepository.save(pedido);
    }
}
