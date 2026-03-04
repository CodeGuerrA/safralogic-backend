package com.safralogic.backend.modules.user.application.exception;
import com.safralogic.backend.shared.exception.BusinessException;

import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.modules.user.domain.enums.UserRole;
import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * Exception lançada quando ocorre falha na atribuição de role.
 */
@Getter
public class RoleAssignmentException extends BusinessException {

    private final UserRole role;

    public RoleAssignmentException(String message, String keycloakId, UserRole role) {
        super(UserErrorCode.ROLE_ASSIGNMENT_FAILED.getMessageKey(), message, HttpStatus.BAD_REQUEST);
        this.role = role;
        addMetadata("keycloakId", keycloakId);
        addMetadata("role", role != null ? role.name() : null);
    }

    public RoleAssignmentException(String message, String keycloakId, UserRole role, Throwable cause) {
        super(UserErrorCode.ROLE_ASSIGNMENT_FAILED.getMessageKey(), message, cause, HttpStatus.BAD_REQUEST);
        this.role = role;
        addMetadata("keycloakId", keycloakId);
        addMetadata("role", role != null ? role.name() : null);
    }
}
