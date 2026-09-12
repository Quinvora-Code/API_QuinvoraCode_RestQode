package com.loloyta.config;

import com.loloyta.config.auditoria.UsuarioActual;
import com.loloyta.service.SesionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Actualiza la ultima actividad de la sesion en cada peticion a la API.
 * (Las tareas programadas ya estan habilitadas en KeepAliveConfig.)
 */
@Configuration
public class ActividadSesionConfig implements WebMvcConfigurer {

    private final SesionService sesionService;

    public ActividadSesionConfig(SesionService sesionService) {
        this.sesionService = sesionService;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new HandlerInterceptor() {
            @Override
            public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
                HttpSession sesion = request.getSession(false);
                if (sesion != null && sesion.getAttribute(UsuarioActual.SESSION_USER_ID) != null) {
                    sesionService.registrarActividad(sesion.getId());
                }
                return true;
            }
        }).addPathPatterns("/api/**");
    }
}
