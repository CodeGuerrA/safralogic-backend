package com.safralogic.backend.modules.user.application.orchestrator;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.agrilibrary.application.facade.AgriculturalLibraryFacade;
import com.safralogic.backend.modules.producer.application.facade.ProducerModuleFacade;
import com.safralogic.backend.modules.user.domain.entity.User;
import com.safralogic.backend.modules.user.domain.port.identity.IdentityProviderPort;
import com.safralogic.backend.modules.user.domain.port.persistence.UserSavePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class DeactivateUserOrchestrator {

    private final UserSavePort userSavePort;
    private final IdentityProviderPort identityProviderPort;
    private final ProducerModuleFacade producerModuleFacade;
    private final AgriculturalLibraryFacade agriculturalLibraryFacade;

    @Transactional
    public void execute(User user) {

        // Inativa no provedor de identidade primeiro (operação externa)
        identityProviderPort.deactivateUser(user.getKeycloakId());

        // Inativa o usuário no domínio e salva
        user.deactivate();
        userSavePort.save(user);

        // Cascata lógica de soft delete para os módulos de Biblioteca e Produtor
        log.info("Disparando desativacao em cascata para bibliotecas e produtores do usuario: userId={}",
                user.getKeycloakId());
        agriculturalLibraryFacade.deactivateLibrariesByUserId(user.getKeycloakId());
        producerModuleFacade.deactivateProducersByUserId(user.getKeycloakId());

        log.info("Usuário desativado com sucesso (soft delete e cascata): userId={}, username={}", user.getKeycloakId(),
                user.getUsername());
    }
}
