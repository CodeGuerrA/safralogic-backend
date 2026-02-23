package com.safralogic.backend.modules.user.application.exception;

import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.modules.user.domain.enums.UserRole;

import lombok.Getter;

import org.springframework.http.HttpStatus;

/**
 * Exception lancada quando ocorre falha na atribuicao de role.
 */
@Getter
public class RoleAssignmentException extends UserException {

    private final UserRole role;

    public RoleAssignmentException(String message, String keycloakId, UserRole role) {
        super(UserErrorCode.ROLE_ASSIGNMENT_FAILED.getMessageKey(), message, HttpStatus.BAD_REQUEST, keycloakId);
        this.role = role;
        addMetadata("role", role.name());
    }

    public RoleAssignmentException(String message, String keycloakId, UserRole role, Throwable cause) {
        super(UserErrorCode.ROLE_ASSIGNMENT_FAILED.getMessageKey(), message, HttpStatus.BAD_REQUEST, keycloakId, cause);
        this.role = role;
        addMetadata("role", role.name());
    }
}
