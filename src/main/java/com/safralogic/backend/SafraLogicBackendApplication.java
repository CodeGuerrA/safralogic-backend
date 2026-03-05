package com.safralogic.backend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.data.web.config.EnableSpringDataWebSupport;

import static org.springframework.data.web.config.EnableSpringDataWebSupport.PageSerializationMode.VIA_DTO;

@SpringBootApplication
@ConfigurationPropertiesScan
/**
 * Ativa o suporte web do Spring Data com serialização via DTO.
 * Isso estabiliza a estrutura JSON das respostas paginadas (Page), 
 * movendo metadados como totalElements e totalPages para um objeto "page" padronizado,
 * evitando avisos de instabilidade nos logs e facilitando o consumo pelo Frontend.
 */
@EnableSpringDataWebSupport(pageSerializationMode = VIA_DTO)
public class SafraLogicBackendApplication {

	public static void main(String[] args) {
		SpringApplication.run(SafraLogicBackendApplication.class, args);
	}

}
