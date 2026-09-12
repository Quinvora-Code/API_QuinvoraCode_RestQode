package com.loloyta.config.auditoria;

import jakarta.servlet.http.HttpSession;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.Optional;
import java.util.function.Supplier;

/**
 * Obtiene el id del usuario logueado sin depender de la inyeccion de Spring, para
 * poder usarlo desde callbacks de JPA. Fuera de una peticion HTTP (tareas programadas,
 * mensajes WebSocket) no hay usuario y devuelve vacio.
 */
public final class UsuarioActual {

    /** Mismo atributo de sesion que usa AuthServiceImpl al iniciar sesion. */
    public static final String SESSION_USER_ID = "SESSION_USER_ID";

    /** Usuario de los mensajes WebSocket, que no pasan por una peticion HTTP. */
    private static final ThreadLocal<Long> USUARIO_MENSAJE = new ThreadLocal<>();

    private UsuarioActual() {
    }

    /** Ejecuta una accion atribuyendola a un usuario (para auditar mensajes WebSocket). */
    public static <T> T ejecutarComo(Long usuarioId, Supplier<T> accion) {
        Long previo = USUARIO_MENSAJE.get();
        USUARIO_MENSAJE.set(usuarioId);
        try {
            return accion.get();
        } finally {
            if (previo == null) USUARIO_MENSAJE.remove();
            else USUARIO_MENSAJE.set(previo);
        }
    }

    public static Optional<Long> id() {
        Long deMensaje = USUARIO_MENSAJE.get();
        if (deMensaje != null) {
            return Optional.of(deMensaje);
        }

        RequestAttributes atributos = RequestContextHolder.getRequestAttributes();
        if (!(atributos instanceof ServletRequestAttributes servlet)) {
            return Optional.empty();
        }

        HttpSession sesion = servlet.getRequest().getSession(false);
        if (sesion == null) {
            return Optional.empty();
        }

        Object valor = sesion.getAttribute(SESSION_USER_ID);
        if (valor == null) {
            return Optional.empty();
        }

        try {
            return Optional.of(Long.valueOf(String.valueOf(valor)));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }
}
