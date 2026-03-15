package com.safralogic.backend.modules.producer.domain.port;

public interface ProducerExistencePort {

    boolean existsByEmail(String email);

    boolean existsByDocument(String document);
}
