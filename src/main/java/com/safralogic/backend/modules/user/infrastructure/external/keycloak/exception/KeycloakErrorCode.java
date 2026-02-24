package com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum KeycloakErrorCode {

    KEYCLOAK_USER_CREATION_FAILED("keycloak.user.creation.failed"),
    KEYCLOAK_USER_DELETION_FAILED("keycloak.user.deletion.failed"),
    KEYCLOAK_USER_REACTIVATION_FAILED("keycloak.user.reactivation.failed"),
    KEYCLOAK_ROLLBACK_FAILED("keycloak.rollback.failed"),
    KEYCLOAK_PASSWORD_UPDATE_FAILED("keycloak.password.update.failed"),
    KEYCLOAK_USER_NOT_FOUND("keycloak.user.not.found"),
    KEYCLOAK_USER_UPDATE_FAILED("keycloak.user.update.failed"),
    KEYCLOAK_INTEGRATION_ERROR("keycloak.integration.error"),
    KEYCLOAK_CONNECTIVITY_ERROR("keycloak.connectivity.error"),
    KEYCLOAK_PASSWORD_CHANGE_REQUIRED("keycloak.password.change.required"),
    KEYCLOAK_AUTHENTICATION_FAILED("keycloak.authentication.failed"),
    KEYCLOAK_ROLE_ERROR("keycloak.role.error"); // Falha ao gerenciar roles no Keycloak

    private final String errorCode;
}
