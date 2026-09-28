package com.loloyta;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.security.crypto.password.PasswordEncoder;

@SpringBootApplication
@EnableJpaRepositories
public class SystemLoloytaApplication {

	public static void main(String[] args) {

		// Antes que nada: el sistema trabaja en hora de Peru, no en la del servidor
		com.loloyta.config.ZonaHorariaConfig.aplicar();

		SpringApplication.run(SystemLoloytaApplication.class, args);

		System.out.println("SISTEMA LOLOYTA INICIALIZADO SATISFACTORIAMENTE:)");
	}



}
