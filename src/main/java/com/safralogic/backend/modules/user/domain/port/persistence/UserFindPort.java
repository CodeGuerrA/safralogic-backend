package com.safralogic.backend.modules.user.domain.port.persistence;

import java.util.List;
import java.util.Optional;

import com.safralogic.backend.modules.user.domain.entity.User;

public interface UserFindPort {
    Optional<User> findByEmail(String email);

    Optional<User> findByKeycloakId(String keycloakId);

    Optional<User> findByIdIncludingInactive(String keycloakId);

    List<User> findAll();

    List<String> findUsernamesByBaseUsername(String baseUsername);

    String findIdByUsername(String username);
}
