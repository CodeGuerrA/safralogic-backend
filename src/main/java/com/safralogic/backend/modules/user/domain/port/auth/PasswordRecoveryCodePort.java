package com.safralogic.backend.modules.user.domain.port.auth;

import java.time.Duration;

public interface PasswordRecoveryCodePort {
    void save(String email, String code, Duration ttl);

    String get(String email);

    void delete(String email);
}
