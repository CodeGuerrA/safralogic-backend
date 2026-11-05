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

    /** Resolve o keycloakId pelo login digitado (usuário ou e-mail, sem diferenciar maiúsculas). */
    String findIdByLogin(String login);
}
