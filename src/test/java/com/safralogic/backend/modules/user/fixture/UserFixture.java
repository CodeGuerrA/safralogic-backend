package com.safralogic.backend.modules.user.fixture;

import java.time.LocalDateTime;

import com.safralogic.backend.modules.user.api.dto.request.CreateUserRequest;
import com.safralogic.backend.modules.user.api.dto.response.UserResponse;
import com.safralogic.backend.modules.user.domain.dto.CreateUserDomainRequest;
import com.safralogic.backend.modules.user.domain.entity.User;

/**
 * FIXTURE FACTORY: Fábrica de dados para os testes do módulo User.
 * Provedor de dados mockados para garantir consistência e agilidade na criação
 * de cenários de teste.
 */
public final class UserFixture {

    private UserFixture() {
    }

    /**
     * Retorna uma instância completa da entidade {@link User} para testes de
     * domínio.
     */
    public static User validUser() {
        return User.builder()
                .username("joao.silva")
                .email("joao.silva@email.com")
                .keycloakId("uuid-keycloak-123")
                .firstName("Joao")
                .lastName("Silva")
                .active(true)
                .createdAt(LocalDateTime.now())
                .build();
    }

    /**
     * Retorna um DTO de requisição de domínio para criação de usuários.
     */
    public static CreateUserDomainRequest validCreateDomainRequest() {
        return new CreateUserDomainRequest(
                "joao.silva@email.com",
                "Joao",
                "Silva");
    }

    /**
     * Retorna um DTO de requisição de API para criação de usuários.
     */
    public static CreateUserRequest validCreateRequest() {
        return new CreateUserRequest(
                "joao.silva@email.com",
                "Joao",
                "Silva");
    }

    /**
     * Retorna um DTO de resposta padrão da API de usuários.
     */
    public static UserResponse validResponse() {
        return new UserResponse(
                "uuid-keycloak-123",
                "joao.silva",
                "Joao",
                "Silva",
                "joao.silva@email.com",
                null);
    }
}
