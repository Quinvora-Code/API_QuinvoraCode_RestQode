package com.loloyta.config.auditoria;

import com.loloyta.model.ConsumoLote;
import com.loloyta.model.DetalleMovimiento;
import com.loloyta.model.EntidadAuditable;
import com.loloyta.model.Movimiento;
import jakarta.annotation.PostConstruct;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.PersistenceUnitUtil;
import jakarta.servlet.http.HttpServletRequest;
import org.hibernate.collection.spi.PersistentCollection;
import org.hibernate.engine.spi.SessionFactoryImplementor;
import org.hibernate.event.service.spi.EventListenerRegistry;
import org.hibernate.event.spi.*;
import org.hibernate.persister.entity.AbstractEntityPersister;
import org.hibernate.persister.entity.EntityPersister;
import org.hibernate.proxy.HibernateProxy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.temporal.Temporal;
import java.util.*;

/**
 * Registra en auditoria_log cada alta, modificacion y baja de las entidades de negocio,
 * con el valor anterior y el nuevo de cada campo. Se escribe en la misma transaccion que
 * el cambio: si el cambio se revierte, su auditoria tambien.
 */
@Component
public class AuditoriaHibernateListener implements PostInsertEventListener, PostUpdateEventListener, PostDeleteEventListener {

    private static final Logger log = LoggerFactory.getLogger(AuditoriaHibernateListener.class);

    /** Tablas que ya son bitacoras: auditarlas duplicaria informacion sin aportar. */
    private static final Set<Class<?>> EXCLUIDAS = Set.of(Movimiento.class, DetalleMovimiento.class, ConsumoLote.class);

    /** Campos que nunca se guardan ni se consideran un cambio relevante. */
    private static final Set<String> CAMPOS_OMITIDOS = Set.of("password", "fechaActualizacion", "usuarioActualizacionId");

    private final EntityManagerFactory entityManagerFactory;
    private final JdbcTemplate jdbcTemplate;
    private PersistenceUnitUtil unidadPersistencia;

    public AuditoriaHibernateListener(EntityManagerFactory entityManagerFactory, JdbcTemplate jdbcTemplate) {
        this.entityManagerFactory = entityManagerFactory;
        this.jdbcTemplate = jdbcTemplate;
    }

    @PostConstruct
    void registrar() {
        SessionFactoryImplementor fabrica = entityManagerFactory.unwrap(SessionFactoryImplementor.class);
        EventListenerRegistry registro = fabrica.getServiceRegistry().getService(EventListenerRegistry.class);
        registro.appendListeners(EventType.POST_INSERT, this);
        registro.appendListeners(EventType.POST_UPDATE, this);
        registro.appendListeners(EventType.POST_DELETE, this);
        unidadPersistencia = entityManagerFactory.getPersistenceUnitUtil();
    }

    @Override
    public boolean requiresPostCommitHandling(EntityPersister persister) {
        return false;
    }

    @Override
    public void onPostInsert(PostInsertEvent evento) {
        if (!auditable(evento.getEntity())) return;
        guardar("CREAR", evento.getPersister(), evento.getId(), null, evento.getState(), null);
    }

    @Override
    public void onPostUpdate(PostUpdateEvent evento) {
        if (!auditable(evento.getEntity())) return;

        String[] nombres = evento.getPersister().getPropertyNames();
        Object[] antes = evento.getOldState();
        Object[] despues = evento.getState();

        List<String> modificados = new ArrayList<>();
        for (int i = 0; i < nombres.length; i++) {
            if (CAMPOS_OMITIDOS.contains(nombres[i])) continue;
            Object anterior = antes == null ? null : valorPlano(antes[i]);
            Object nuevo = valorPlano(despues[i]);
            if (anterior == Ausente.COLECCION || nuevo == Ausente.COLECCION) continue;
            if (!Objects.equals(normalizar(anterior), normalizar(nuevo))) {
                modificados.add(nombres[i]);
            }
        }
        if (modificados.isEmpty()) return;

        guardar("ACTUALIZAR", evento.getPersister(), evento.getId(), antes, despues, String.join(", ", modificados));
    }

    @Override
    public void onPostDelete(PostDeleteEvent evento) {
        if (!auditable(evento.getEntity())) return;
        guardar("ELIMINAR", evento.getPersister(), evento.getId(), evento.getDeletedState(), null, null);
    }

    private boolean auditable(Object entidad) {
        return entidad instanceof EntidadAuditable && !EXCLUIDAS.contains(entidad.getClass());
    }

    private void guardar(String accion, EntityPersister persister, Object id, Object[] antes, Object[] despues, String modificados) {
        try {
            String[] nombres = persister.getPropertyNames();
            String tabla = persister instanceof AbstractEntityPersister p ? p.getTableName() : persister.getEntityName();

            jdbcTemplate.update(
                    "INSERT INTO auditoria_log (tabla, entidad, registro_id, accion, usuario_id, campos_modificados, " +
                    "datos_anteriores, datos_nuevos, ip, fecha) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    tabla,
                    persister.getEntityName().substring(persister.getEntityName().lastIndexOf('.') + 1),
                    id == null ? null : String.valueOf(id),
                    accion,
                    UsuarioActual.id().orElse(null),
                    modificados == null ? null : recortar(modificados, 500),
                    antes == null ? null : aJson(nombres, antes),
                    despues == null ? null : aJson(nombres, despues),
                    ipActual(),
                    Timestamp.valueOf(LocalDateTime.now()));
        } catch (Exception e) {
            // La auditoria nunca debe impedir la operacion de negocio
            log.error("No se pudo registrar la auditoria de {} {}", persister.getEntityName(), id, e);
        }
    }

    /** Serializa el estado como JSON plano; las relaciones se guardan por su id. */
    private String aJson(String[] nombres, Object[] estado) {
        StringBuilder json = new StringBuilder("{");
        boolean primero = true;
        for (int i = 0; i < nombres.length; i++) {
            if (CAMPOS_OMITIDOS.contains(nombres[i]) && !"fechaActualizacion".equals(nombres[i])) continue;
            Object valor = valorPlano(estado[i]);
            if (valor == Ausente.COLECCION) continue;

            if (!primero) json.append(',');
            primero = false;
            json.append('"').append(escapar(nombres[i])).append("\":");
            if (valor == null) json.append("null");
            else if (valor instanceof Number || valor instanceof Boolean) json.append(valor);
            else json.append('"').append(escapar(String.valueOf(valor))).append('"');
        }
        return json.append('}').toString();
    }

    private enum Ausente { COLECCION }

    private Object valorPlano(Object valor) {
        if (valor == null) return null;
        if (valor instanceof PersistentCollection<?> || valor instanceof Collection<?> || valor instanceof Map<?, ?>) return Ausente.COLECCION;
        if (valor instanceof HibernateProxy proxy) return proxy.getHibernateLazyInitializer().getIdentifier();
        if (valor instanceof Enum<?> e) return e.name();
        if (valor instanceof Temporal) return valor.toString();
        if (valor.getClass().isAnnotationPresent(jakarta.persistence.Entity.class)) {
            try {
                return unidadPersistencia.getIdentifier(valor);
            } catch (Exception e) {
                return null;
            }
        }
        return valor;
    }

    /** 10.00 y 10.0000 son el mismo precio: no deben contar como cambio. */
    private Object normalizar(Object valor) {
        if (valor instanceof java.math.BigDecimal decimal) return decimal.stripTrailingZeros();
        if (valor instanceof Number numero) return numero.toString();
        return valor;
    }

    private String ipActual() {
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes atributos)) return null;
        HttpServletRequest peticion = atributos.getRequest();
        String reenviada = peticion.getHeader("X-Forwarded-For");
        String ip = reenviada != null && !reenviada.isBlank() ? reenviada.split(",")[0].trim() : peticion.getRemoteAddr();
        return recortar(ip, 45);
    }

    private static String escapar(String texto) {
        StringBuilder sb = new StringBuilder(texto.length());
        for (char c : texto.toCharArray()) {
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
                    else sb.append(c);
                }
            }
        }
        return sb.toString();
    }

    private static String recortar(String texto, int maximo) {
        return texto == null || texto.length() <= maximo ? texto : texto.substring(0, maximo);
    }
}
