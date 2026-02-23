package com.safralogic.backend.modules.user.domain.port.persistence;

public interface UserDeletePort {

    void deleteByEmail(String email);

    void deleteByKeycloakId(String keycloakId);
}
