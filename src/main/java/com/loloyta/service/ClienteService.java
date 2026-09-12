package com.loloyta.service;

import com.loloyta.model.Cliente;
import com.loloyta.model.enums.TipoDocumento;
import com.loloyta.repository.ClienteRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ClienteService {

    private final ClienteRepository repository;

    public ClienteService(ClienteRepository repository) {
        this.repository = repository;
    }

    public Cliente obtener(Long id) {
        return repository.findById(id).orElseThrow(() -> new IllegalStateException("El cliente no existe."));
    }

    public Cliente clientesVarios() {
        return obtener(Cliente.CLIENTES_VARIOS_ID);
    }

    @Transactional
    public Cliente guardar(Cliente datos) {
        TipoDocumento tipo = datos.getTipoDocumento() == null ? TipoDocumento.SIN_DOCUMENTO : datos.getTipoDocumento();
        String numero = normalizarNumero(datos.getNumeroDocumento());
        validarDocumento(tipo, numero);

        if (datos.getNombre() == null || datos.getNombre().trim().length() < 2) {
            throw new IllegalStateException("El nombre o razon social es obligatorio.");
        }

        if (numero != null) {
            repository.findByTipoDocumentoAndNumeroDocumento(tipo, numero).ifPresent(existente -> {
                if (!existente.getId().equals(datos.getId())) {
                    throw new IllegalStateException("Ya existe un cliente con " + tipo + " " + numero + ".");
                }
            });
        }

        Cliente cliente = datos.getId() == null ? new Cliente() : obtener(datos.getId());
        cliente.setTipoDocumento(tipo);
        cliente.setNumeroDocumento(numero);
        cliente.setNombre(datos.getNombre().trim());
        cliente.setDireccion(vacioANull(datos.getDireccion()));
        cliente.setTelefono(vacioANull(datos.getTelefono()));
        cliente.setCorreo(vacioANull(datos.getCorreo()));
        cliente.setActivo(datos.getActivo() == null || datos.getActivo());
        return repository.save(cliente);
    }

    /** Usado al cobrar: reutiliza el cliente si ya existe y actualiza su nombre/direccion. */
    @Transactional
    public Cliente buscarOCrear(TipoDocumento tipo, String numeroDocumento, String nombre, String direccion) {
        if (tipo == null || tipo == TipoDocumento.SIN_DOCUMENTO) {
            return clientesVarios();
        }

        String numero = normalizarNumero(numeroDocumento);
        validarDocumento(tipo, numero);

        Cliente cliente = repository.findByTipoDocumentoAndNumeroDocumento(tipo, numero).orElseGet(() -> {
            Cliente nuevo = new Cliente();
            nuevo.setTipoDocumento(tipo);
            nuevo.setNumeroDocumento(numero);
            return nuevo;
        });

        if (nombre != null && !nombre.isBlank()) cliente.setNombre(nombre.trim());
        if (direccion != null && !direccion.isBlank()) cliente.setDireccion(direccion.trim());
        if (cliente.getNombre() == null || cliente.getNombre().isBlank()) {
            throw new IllegalStateException("Ingresa el nombre o razon social del cliente.");
        }
        return repository.save(cliente);
    }

    public void validarDocumento(TipoDocumento tipo, String numero) {
        if (tipo == null || tipo == TipoDocumento.SIN_DOCUMENTO) return;
        if (numero == null) {
            throw new IllegalStateException("Ingresa el numero de " + tipo + ".");
        }
        switch (tipo) {
            case DNI -> { if (!numero.matches("\\d{8}")) throw new IllegalStateException("El DNI debe tener 8 digitos."); }
            case RUC -> { if (!numero.matches("(10|15|17|20)\\d{9}")) throw new IllegalStateException("El RUC debe tener 11 digitos y empezar con 10, 15, 17 o 20."); }
            default -> { if (!numero.matches("[A-Za-z0-9]{6,12}")) throw new IllegalStateException("El documento debe tener entre 6 y 12 caracteres alfanumericos."); }
        }
    }

    private static String normalizarNumero(String numero) {
        if (numero == null) return null;
        String limpio = numero.replaceAll("\\s", "").toUpperCase();
        return limpio.isEmpty() ? null : limpio;
    }

    private static String vacioANull(String texto) {
        return texto == null || texto.isBlank() ? null : texto.trim();
    }
}
