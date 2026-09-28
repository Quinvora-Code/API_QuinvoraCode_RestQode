package com.loloyta.config;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Configuration;

import java.time.LocalDateTime;
import java.util.TimeZone;

/**
 * Todo el sistema trabaja en hora de Peru.
 *
 * Las fechas se guardan con LocalDateTime.now(), que toma la zona horaria de la
 * maquina donde corre la aplicacion. Los servidores (Render, Azure) trabajan en
 * UTC, asi que sin esto cada registro quedaba grabado 5 horas adelantado y el
 * "movimientos de hoy" cambiaba de dia a las 7 de la noche.
 */
@Configuration
public class ZonaHorariaConfig {

    public static final String ZONA = "America/Lima";

    private static final Logger log = LoggerFactory.getLogger(ZonaHorariaConfig.class);

    /** Tambien se llama desde main(), antes de que arranque el contexto de Spring. */
    public static void aplicar() {
        TimeZone.setDefault(TimeZone.getTimeZone(ZONA));
        System.setProperty("user.timezone", ZONA);
    }

    @PostConstruct
    void alIniciar() {
        aplicar();
        log.info("Zona horaria del sistema: {} (son las {})", ZONA, LocalDateTime.now());
    }
}
