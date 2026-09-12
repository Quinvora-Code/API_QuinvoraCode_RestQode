package com.loloyta.service;

import com.loloyta.model.SesionUsuario;
import com.loloyta.model.Usuario;
import com.loloyta.model.enums.MotivoCierreSesion;
import com.loloyta.repository.SesionUsuarioRepository;
import com.loloyta.repository.UsuarioRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.HttpSessionEvent;
import jakarta.servlet.http.HttpSessionListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Registro de sesiones activas, cierre forzado y bloqueo por intentos fallidos.
 * Implementa HttpSessionListener para enterarse cuando una sesion expira.
 */
@Service
public class SesionService implements HttpSessionListener {

    /** Solo se actualiza "ultima actividad" una vez por minuto por sesion, para no escribir en cada clic. */
    private static final long SEGUNDOS_ENTRE_ACTUALIZACIONES = 60;

    private final Map<String, HttpSession> sesionesVivas = new ConcurrentHashMap<>();
    private final Map<String, LocalDateTime> ultimoToque = new ConcurrentHashMap<>();

    private final SesionUsuarioRepository sesionRepository;
    private final UsuarioRepository usuarioRepository;
    private final ConfiguracionService configuracionService;

    public SesionService(SesionUsuarioRepository sesionRepository, UsuarioRepository usuarioRepository,
                         ConfiguracionService configuracionService) {
        this.sesionRepository = sesionRepository;
        this.usuarioRepository = usuarioRepository;
        this.configuracionService = configuracionService;
    }

    // ---------------- ciclo de vida HTTP ----------------

    @Override
    public void sessionCreated(HttpSessionEvent evento) {
        sesionesVivas.put(evento.getSession().getId(), evento.getSession());
    }

    @Override
    public void sessionDestroyed(HttpSessionEvent evento) {
        String id = evento.getSession().getId();
        sesionesVivas.remove(id);
        ultimoToque.remove(id);
        cerrar(id, MotivoCierreSesion.EXPIRADA);
    }

    // ---------------- inicio de sesion ----------------

    /** Lanza error si la cuenta sigue bloqueada. */
    public void verificarBloqueo(Usuario usuario) {
        if (usuario.estaBloqueado()) {
            throw new RuntimeException("La cuenta esta bloqueada por intentos fallidos hasta las "
                    + usuario.getBloqueadoHasta().toLocalTime().withNano(0) + ". Intenta mas tarde o pide a un administrador que la desbloquee.");
        }
    }

    @Transactional
    public String registrarIntentoFallido(Usuario usuario) {
        int maximo = configuracionService.entero(ConfiguracionService.MAX_INTENTOS_LOGIN, 5);
        int intentos = usuario.getIntentosFallidos() + 1;
        usuario.setIntentosFallidos(intentos);

        String mensaje = "Usuario o contraseña incorrectos";
        if (intentos >= maximo) {
            int minutos = configuracionService.entero(ConfiguracionService.MINUTOS_BLOQUEO, 15);
            usuario.setBloqueadoHasta(LocalDateTime.now().plusMinutes(minutos));
            usuario.setIntentosFallidos(0);
            mensaje = "Demasiados intentos fallidos. La cuenta quedo bloqueada " + minutos + " minutos.";
        } else if (maximo - intentos <= 2) {
            mensaje += ". Te quedan " + (maximo - intentos) + " intento(s) antes del bloqueo.";
        }
        usuarioRepository.save(usuario);
        return mensaje;
    }

    @Transactional
    public void registrarInicio(Usuario usuario, HttpSession sesion, HttpServletRequest peticion) {
        usuario.setIntentosFallidos(0);
        usuario.setBloqueadoHasta(null);
        usuarioRepository.save(usuario);

        LocalDateTime ahora = LocalDateTime.now();
        SesionUsuario registro = new SesionUsuario();
        registro.setUsuarioId(usuario.getId());
        registro.setSessionId(sesion.getId());
        registro.setIp(ip(peticion));
        String agente = peticion.getHeader("User-Agent");
        registro.setUserAgent(agente == null ? null : agente.substring(0, Math.min(agente.length(), 255)));
        registro.setFechaInicio(ahora);
        registro.setUltimaActividad(ahora);
        registro.setActiva(true);
        sesionRepository.save(registro);
        sesionesVivas.put(sesion.getId(), sesion);
    }

    @Transactional
    public void registrarLogout(String sessionId) {
        cerrar(sessionId, MotivoCierreSesion.LOGOUT);
    }

    public void registrarActividad(String sessionId) {
        LocalDateTime ahora = LocalDateTime.now();
        LocalDateTime anterior = ultimoToque.get(sessionId);
        if (anterior != null && anterior.plusSeconds(SEGUNDOS_ENTRE_ACTUALIZACIONES).isAfter(ahora)) return;

        ultimoToque.put(sessionId, ahora);
        sesionRepository.findFirstBySessionIdAndActivaTrueOrderByIdDesc(sessionId).ifPresent(s -> {
            s.setUltimaActividad(ahora);
            sesionRepository.save(s);
        });
    }

    // ---------------- administracion ----------------

    @Transactional(readOnly = true)
    public List<Map<String, Object>> activas(String sessionIdActual) {
        return sesionRepository.findByActivaTrueOrderByUltimaActividadDesc().stream().map(s -> {
            Usuario u = usuarioRepository.findById(s.getUsuarioId()).orElse(null);
            Map<String, Object> fila = new LinkedHashMap<>();
            fila.put("id", s.getId());
            fila.put("usuarioId", s.getUsuarioId());
            fila.put("usuarioNombre", u == null ? "Usuario " + s.getUsuarioId() : (u.getNombre() + " " + u.getApellido()).trim());
            fila.put("username", u == null ? null : u.getUsername());
            fila.put("ip", s.getIp());
            fila.put("userAgent", s.getUserAgent());
            fila.put("fechaInicio", s.getFechaInicio());
            fila.put("ultimaActividad", s.getUltimaActividad());
            fila.put("esSesionActual", s.getSessionId().equals(sessionIdActual));
            return fila;
        }).toList();
    }

    @Transactional
    public void cerrarForzada(Long sesionId, String sessionIdActual) {
        SesionUsuario registro = sesionRepository.findById(sesionId)
                .orElseThrow(() -> new IllegalStateException("La sesion no existe."));
        if (registro.getSessionId().equals(sessionIdActual)) {
            throw new IllegalStateException("No puedes cerrar tu propia sesion desde aqui; usa Cerrar sesion.");
        }
        cerrar(registro.getSessionId(), MotivoCierreSesion.FORZADA);

        HttpSession viva = sesionesVivas.remove(registro.getSessionId());
        if (viva != null) {
            try {
                viva.invalidate();
            } catch (IllegalStateException yaInvalidada) {
                // la sesion ya habia expirado
            }
        }
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> bloqueados() {
        return usuarioRepository.findAll().stream()
                .filter(Usuario::estaBloqueado)
                .map(u -> {
                    Map<String, Object> fila = new LinkedHashMap<>();
                    fila.put("id", u.getId());
                    fila.put("nombre", (u.getNombre() + " " + u.getApellido()).trim());
                    fila.put("username", u.getUsername());
                    fila.put("intentosFallidos", u.getIntentosFallidos());
                    fila.put("bloqueadoHasta", u.getBloqueadoHasta());
                    return fila;
                }).toList();
    }

    @Transactional
    public void desbloquear(Long usuarioId) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new IllegalStateException("El usuario no existe."));
        usuario.setBloqueadoHasta(null);
        usuario.setIntentosFallidos(0);
        usuarioRepository.save(usuario);
    }

    private void cerrar(String sessionId, MotivoCierreSesion motivo) {
        sesionRepository.findFirstBySessionIdAndActivaTrueOrderByIdDesc(sessionId).ifPresent(s -> {
            s.setActiva(false);
            s.setFechaFin(LocalDateTime.now());
            s.setMotivoCierre(motivo);
            sesionRepository.save(s);
        });
    }

    private static String ip(HttpServletRequest peticion) {
        String reenviada = peticion.getHeader("X-Forwarded-For");
        String ip = reenviada != null && !reenviada.isBlank() ? reenviada.split(",")[0].trim() : peticion.getRemoteAddr();
        return ip == null ? null : ip.substring(0, Math.min(ip.length(), 45));
    }
}
