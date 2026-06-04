package com.loloyta.config;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.Statement;

@Configuration
@EnableScheduling
public class KeepAliveConfig {

    @Autowired
    private DataSource dataSource;

    // Se ejecuta cada 4 minutos (240,000 milisegundos)
    @Scheduled(fixedRate = 240000)
    public void pingDatabase() {
        try (Connection conn = dataSource.getConnection();
             Statement stmt = conn.createStatement()) {
            // Una consulta que cuesta 0.1ms pero mantiene a Neon despierto
            stmt.execute("SELECT 1"); 
        } catch (Exception e) {
            System.out.println("Error en el ping de la BD");
        }
    }
}