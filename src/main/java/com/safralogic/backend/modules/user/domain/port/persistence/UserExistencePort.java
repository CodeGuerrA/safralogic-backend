package com.safralogic.backend.modules.user.domain.port.persistence;

public interface UserExistencePort {

    boolean existsByEmail(String email);

    boolean existsByKeycloakId(String keycloakId);

    boolean existsByUsername(String username);
}
