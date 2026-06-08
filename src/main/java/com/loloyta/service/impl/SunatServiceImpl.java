package com.loloyta.service.impl;

import com.loloyta.dto.ProveedorSunatDto;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

@Service
public class SunatServiceImpl {

    @Value("${api.decolecta.url}")
    private String apiUrl;

    @Value("${api.decolecta.token}")
    private String apiToken;

    public ProveedorSunatDto consultarRuc(String ruc) {
        try {
            RestTemplate restTemplate = new RestTemplate();
            
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("Authorization", "Bearer " + apiToken);
            
            HttpEntity<String> entity = new HttpEntity<>(headers);

            ResponseEntity<ProveedorSunatDto> response = restTemplate.exchange(
                    apiUrl + ruc,
                    HttpMethod.GET,
                    entity,
                    ProveedorSunatDto.class
            );

            return response.getBody();

        } catch (Exception e) {
            throw new RuntimeException("Error al consultar el RUC. Verifique que el número sea válido y el servicio esté activo.");
        }
    }
}