package com.safralogic.backend.modules.user.domain.port.persistence;

public interface UserUpdateEmailPort {
    void updateEmail(String id, String email);
}
