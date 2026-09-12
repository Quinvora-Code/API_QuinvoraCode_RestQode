package com.loloyta.config;

import com.loloyta.model.EstadoCocina;
import com.loloyta.repository.CocinaRepository;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.LocalDateTime;

/**
 * Los pedidos creados antes de existir el estado de 3 pasos y el contador de espera
 * quedan con {@code estado} y {@code fecha_envio} en NULL (la tabla se actualiza sola
 * vía ddl-auto=update). Este arranque los completa una sola vez:
 * activo = true -> RECIBIDO, activo = false -> LISTO.
 */
@Configuration
public class CocinaEstadoBackfill {

    @Bean
    ApplicationRunner completarEstadosCocina(CocinaRepository cocinaRepository) {
        return args -> {
            cocinaRepository.backfillEstado(EstadoCocina.RECIBIDO, true);
            cocinaRepository.backfillEstado(EstadoCocina.LISTO, false);
            cocinaRepository.backfillFechaEnvio(LocalDateTime.now());
        };
    }
}
