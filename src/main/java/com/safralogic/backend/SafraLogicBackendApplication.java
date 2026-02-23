package com.safralogic.backend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class SafraLogicBackendApplication {

	public static void main(String[] args) {
		SpringApplication.run(SafraLogicBackendApplication.class, args);
	}

}
