package com.safralogic.backend.modules.user.application.orchestrator;

import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;

import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import com.safralogic.backend.modules.user.application.event.UserDeletedEvent;
import com.safralogic.backend.modules.user.domain.entity.User;
import com.safralogic.backend.modules.user.domain.port.identity.IdentityProviderPort;
import com.safralogic.backend.modules.user.domain.port.persistence.UserSavePort;

/**
 * Testes unitários para {@link DeactivateUserOrchestrator}.
 *
 * <p>
 * Cobre os cenários:
 * <ul>
 * <li>Ordem de execução: Keycloak → deactivate() → save() → publishEvent()</li>
 * <li>Soft delete aplicado no domínio antes da persistência</li>
 * <li>Evento UserDeletedEvent publicado com o keycloakId correto</li>
 * </ul>
 */
@ExtendWith(MockitoExtension.class)
class DeactivateUserOrchestratorTest {

    @Mock
    private UserSavePort userSavePort;

    @Mock
    private IdentityProviderPort identityProviderPort;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private DeactivateUserOrchestrator orchestrator;

    /**
     * Cenário: execução completa do fluxo de desativação.
     * Verifica a ordem correta: Keycloak → save → publishEvent.
     */
    @Test
    void should_ExecuteDeactivationInCorrectOrder_when_UserIsActive() {
        // Arrange
        User user = User.builder()
                .keycloakId("keycloak-uuid-001")
                .username("joaosilva")
                .active(true)
                .build();

        // Act
        orchestrator.execute(user);

        // Assert — ordem de execução obrigatória
        InOrder order = inOrder(identityProviderPort, userSavePort, eventPublisher);
        order.verify(identityProviderPort).deactivateUser("keycloak-uuid-001");
        order.verify(userSavePort).save(user);
        order.verify(eventPublisher).publishEvent(org.mockito.ArgumentMatchers.any(UserDeletedEvent.class));
    }

    /**
     * Cenário: soft delete aplicado no domínio antes do save.
     * O usuário deve estar com active=false e deactivatedAt preenchido.
     */
    @Test
    void should_MarkUserAsInactive_when_OrchestratorExecutes() {
        // Arrange
        User user = User.builder()
                .keycloakId("keycloak-uuid-002")
                .username("mariasantos")
                .active(true)
                .build();

        // Act
        orchestrator.execute(user);

        // Assert
        Assertions.assertThat(user.isActive()).isFalse();
        Assertions.assertThat(user.getDeactivatedAt()).isNotNull();
    }

    /**
     * Cenário: evento UserDeletedEvent publicado com o keycloakId correto.
     */
    @Test
    void should_PublishUserDeletedEvent_with_CorrectKeycloakId() {
        // Arrange
        String keycloakId = "keycloak-uuid-003";
        User user = User.builder()
                .keycloakId(keycloakId)
                .username("carlos")
                .active(true)
                .build();

        // Act
        orchestrator.execute(user);

        // Assert
        verify(eventPublisher).publishEvent(new UserDeletedEvent(keycloakId));
    }
}
