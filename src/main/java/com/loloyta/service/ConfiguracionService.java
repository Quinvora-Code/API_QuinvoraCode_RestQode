package com.loloyta.service;

import com.loloyta.model.Configuracion;
import com.loloyta.model.enums.TipoConfiguracion;
import com.loloyta.repository.ConfiguracionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Parametros del sistema guardados en la tabla configuracion. Se leen muchas veces por
 * minuto (KDS, cobros), asi que se mantienen en memoria y se invalidan al modificarlos.
 */
@Service
public class ConfiguracionService {

    public static final String IGV_PORCENTAJE = "general.igv_porcentaje";
    public static final String SEDE_PRINCIPAL = "general.sede_principal_id";
    public static final String KDS_MINUTOS_ALERTA = "kds.minutos_alerta";
    public static final String KDS_MINUTOS_CRITICO = "kds.minutos_critico";
    public static final String DESCONTAR_POR_RECETA = "inventario.descontar_por_receta";
    public static final String ALMACEN_RESTAURANTE = "inventario.almacen_restaurante_id";
    public static final String DIAS_ALERTA_VENCIMIENTO = "inventario.dias_alerta_vencimiento";
    public static final String CAJA_REQUERIR_TURNO = "caja.requerir_turno_abierto";
    public static final String MAX_INTENTOS_LOGIN = "seguridad.max_intentos_login";
    public static final String MINUTOS_BLOQUEO = "seguridad.minutos_bloqueo";
    public static final String COMPROBANTE_POR_DEFECTO = "comprobantes.tipo_por_defecto";
    public static final String COMPRAS_DIAS_COBERTURA = "compras.dias_cobertura";
    public static final String COMPRAS_DIAS_HISTORIAL = "compras.dias_historial";
    public static final String COMPRAS_DIAS_ENTREGA = "compras.dias_entrega_defecto";
    public static final String COMPRAS_FACTOR_SEGURIDAD = "compras.factor_seguridad";
    public static final String ALERTAS_ORDENES_PENDIENTES = "alertas.ordenes_pendientes";
    public static final String ALERTAS_GASTO_FACTOR = "alertas.gasto_diario_factor";
    public static final String ALERTAS_SALIDAS_FACTOR = "alertas.salidas_dia_factor";

    /** ConcurrentHashMap no admite null: un parametro sin valor se guarda como "". */
    private final Map<String, String> cache = new ConcurrentHashMap<>();

    private final ConfiguracionRepository repository;

    public ConfiguracionService(ConfiguracionRepository repository) {
        this.repository = repository;
    }

    public Optional<String> valor(String clave) {
        String valor = cache.computeIfAbsent(clave, k ->
                repository.findById(k).map(c -> c.getValor() == null ? "" : c.getValor()).orElse(""));
        return valor.isBlank() ? Optional.empty() : Optional.of(valor.trim());
    }

    public String texto(String clave, String porDefecto) {
        return valor(clave).orElse(porDefecto);
    }

    public int entero(String clave, int porDefecto) {
        try {
            return valor(clave).map(v -> new BigDecimal(v).intValue()).orElse(porDefecto);
        } catch (NumberFormatException e) {
            return porDefecto;
        }
    }

    public BigDecimal decimal(String clave, BigDecimal porDefecto) {
        try {
            return valor(clave).map(BigDecimal::new).orElse(porDefecto);
        } catch (NumberFormatException e) {
            return porDefecto;
        }
    }

    public boolean booleano(String clave, boolean porDefecto) {
        return valor(clave).map(Boolean::parseBoolean).orElse(porDefecto);
    }

    /** Parametros que guardan un id opcional; vacio significa "no configurado". */
    public Optional<Long> id(String clave) {
        try {
            return valor(clave).map(v -> new BigDecimal(v).longValue());
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }

    public Long sedePrincipalId() {
        return id(SEDE_PRINCIPAL).orElse(1L);
    }

    public List<Configuracion> listar() {
        return repository.findAllByOrderByGrupoAscClaveAsc();
    }

    @Transactional
    public Configuracion actualizar(String clave, String valor) {
        Configuracion parametro = repository.findById(clave)
                .orElseThrow(() -> new IllegalStateException("El parametro " + clave + " no existe."));

        if (!Boolean.TRUE.equals(parametro.getEditable())) {
            throw new IllegalStateException("El parametro " + clave + " no se puede modificar.");
        }

        String limpio = valor == null ? "" : valor.trim();
        validar(parametro.getTipo(), limpio, clave);

        parametro.setValor(limpio);
        Configuracion guardado = repository.save(parametro);
        cache.remove(clave);
        return guardado;
    }

    private void validar(TipoConfiguracion tipo, String valor, String clave) {
        if (valor.isEmpty()) return;

        switch (tipo) {
            case NUMERO -> {
                try {
                    new BigDecimal(valor);
                } catch (NumberFormatException e) {
                    throw new IllegalStateException("El parametro " + clave + " debe ser numerico.");
                }
            }
            case BOOLEANO -> {
                if (!"true".equalsIgnoreCase(valor) && !"false".equalsIgnoreCase(valor)) {
                    throw new IllegalStateException("El parametro " + clave + " debe ser true o false.");
                }
            }
            default -> { }
        }
    }
}
