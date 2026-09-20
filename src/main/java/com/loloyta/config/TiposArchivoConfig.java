package com.loloyta.config;

import org.springframework.boot.web.server.MimeMappings;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.boot.web.server.servlet.ConfigurableServletWebServerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Tipos de archivo que el servidor no conoce por defecto.
 * El manifiesto es el que le dice al celular que icono y que nombre usar
 * cuando el sistema se agrega a la pantalla de inicio.
 */
@Configuration
public class TiposArchivoConfig {

    @Bean
    public WebServerFactoryCustomizer<ConfigurableServletWebServerFactory> tiposAdicionales() {
        return fabrica -> {
            MimeMappings tipos = new MimeMappings(MimeMappings.DEFAULT);
            tipos.add("webmanifest", "application/manifest+json");
            fabrica.setMimeMappings(tipos);
        };
    }
}
