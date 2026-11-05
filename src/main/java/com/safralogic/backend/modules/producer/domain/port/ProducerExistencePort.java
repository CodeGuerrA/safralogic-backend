package com.safralogic.backend.modules.producer.domain.port;

public interface ProducerExistencePort {

    /** E-mail e documento são únicos por conta (userId): a checagem nunca olha a carteira de outro dono. */
    boolean existsByEmailAndUserId(String email, String userId);

    boolean existsByDocumentAndUserId(String document, String userId);
}
