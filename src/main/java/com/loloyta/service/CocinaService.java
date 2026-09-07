package com.loloyta.service;

import com.loloyta.model.Cocina;
import com.loloyta.repository.CocinaRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
}