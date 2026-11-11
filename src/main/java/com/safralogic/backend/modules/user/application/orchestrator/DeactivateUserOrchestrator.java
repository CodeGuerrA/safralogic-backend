package com.safralogic.backend.modules.user.application.orchestrator;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.user.application.event.UserDeletedEvent;
import com.safralogic.backend.modules.user.domain.entity.User;
import com.safralogic.backend.modules.user.domain.port.identity.IdentityProviderPort;
import com.safralogic.backend.modules.user.domain.port.persistence.UserSavePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Orquestrador responsável por coordenar o fluxo completo de desativação de um
 * usuário.
 *
 * <p>
 * Executa as seguintes etapas em ordem transacional:
 * <ol>
 * <li>Desativa o acesso no provedor de identidade (Keycloak)</li>
 * <li>Aplica o Soft Delete no domínio e persiste no banco</li>
 * <li>Publica o evento {@code UserDeletedEvent} para cascata lógica nos módulos
 * dependentes</li>
 * </ol>
 *
 * <p>
 * Anotado como {@code @Component} pois é um orquestrador utilitário — não
 * contém
 * lógica de negócio própria, apenas coordena serviços e ports especializados.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DeactivateUserOrchestrator {

    private final UserSavePort userSavePort;
    private final IdentityProviderPort identityProviderPort;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public void execute(User user) {
        identityProviderPort.deactivateUser(user.getKeycloakId());
        // O Keycloak já mudou antes do commit: se o banco ou um ouvinte do evento falhar, reabilita.
        AfterTransaction.rollback("desativação do userId=" + user.getKeycloakId(),
                () -> identityProviderPort.reactivateUser(user.getKeycloakId()));

        user.deactivate();
        userSavePort.save(user);

        log.info("Publicando UserDeletedEvent para cascata: userId={}", user.getKeycloakId());
        eventPublisher.publishEvent(new UserDeletedEvent(user.getKeycloakId()));

        log.info("Usuário desativado com sucesso (soft delete e cascata): userId={}", user.getKeycloakId());
        // PII: username só em debug, conforme Pilar 8
        log.debug("Detalhes do usuário desativado: userId={}, username={}", user.getKeycloakId(), user.getUsername());
    }
}
