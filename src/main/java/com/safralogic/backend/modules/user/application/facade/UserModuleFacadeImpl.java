package com.safralogic.backend.modules.user.application.facade;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.user.application.orchestrator.DeactivateUserOrchestrator;
import com.safralogic.backend.modules.user.application.orchestrator.ReactivateUserOrchestrator;
import com.safralogic.backend.modules.user.application.orchestrator.SaveUserOrchestrator;
import com.safralogic.backend.modules.user.application.orchestrator.UpdateUserOrchestrator;
import com.safralogic.backend.modules.user.application.service.user.*;
import com.safralogic.backend.modules.user.domain.dto.CreateUserDomainRequest;
import com.safralogic.backend.modules.user.domain.entity.User;
import com.safralogic.backend.modules.user.domain.enums.UserRole;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Facade principal para o módulo de Usuário.
 * Atua como uma fachada simplificada para a camada de Aplicação,
 * escondendo a complexidade de múltiplos serviços e orquestradores do
 * Controller.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class UserModuleFacadeImpl implements UserModuleFacade {

    private static final String USER_ID_LOG = "userId={}";

    private final UserCreationService userCreationService;
    private final UserDeletionService userDeletionService;
    private final UserReactivationService userReactivationService;
    private final SaveUserOrchestrator saveUserOrchestrator;
    private final DeactivateUserOrchestrator deactivateUserOrchestrator;
    private final ReactivateUserOrchestrator reactivateUserOrchestrator;
    private final UpdateUserOrchestrator updateUserOrchestrator;
    private final UserPermanentPasswordService userPermanentPasswordService;
    private final UserRoleAssignmentService userRoleAssignmentService;
    private final UserRoleRemoverService userRoleRemoverService;
    private final UserInitialPasswordService userInitialPasswordService;
    private final UserPasswordChangeService userPasswordChangeService;

    /**
     * Cria um novo usuário, coordenando a validação, criação da entidade e
     * persistência.
     *
     * @param request dados para criação
     * @return Usuário criado e salvo
     */
    @Override
    public User createUser(CreateUserDomainRequest request) {
        log.info("Facade: Solicitação de criação de usuário recebida");
        log.debug("email={}", request.email());

        // 1. Delega a criação da entidade de domínio (regras de negócio puras)
        User user = userCreationService.create(request);

        // 2. Delega a orquestração do salvamento (Keycloak + Banco)
        return saveUserOrchestrator.execute(user);
    }

    /**
     * Deleta um usuário existente, coordenando a remoção no provedor de identidade
     * e no banco de dados.
     */
    @Override
    public void deleteUser(String userId) {
        log.info("Facade: Solicitação de deleção de usuário recebida para userId={}", userId);

        // 1. Delega a busca e validação do usuário
        User user = userDeletionService.findForDeletion(userId);

        // 2. Delega a orquestração da deleção (Keycloak + Banco)
        deactivateUserOrchestrator.execute(user);
    }

    @Override
    public User updateUserEmail(String userId, String email) {
        log.info("Facade: Solicitação de atualização de email recebida para userId={}", userId);

        return updateUserOrchestrator.execute(userId, email);
    }

    /**
     * Reativa um usuário que estava inativo, coordenando a reativação no
     * banco de dados e no provedor de identidade.
     */
    @Override
    public void reactivateUser(String userId) {
        log.info("Facade: Solicitação de reativação de usuário recebida para userId={}", userId);

        // 1. Delega a busca e validação do usuário (inclusive inativos)
        User user = userReactivationService.findForReactivation(userId);

        // 2. Delega a orquestração da reativação (Keycloak + Banco)
        reactivateUserOrchestrator.execute(user);
    }

    @Override
    public void setFirstAccessPassword(String userId, String temporaryPassword, String newPassword) {
        log.info("Facade: Solicitacao de definicao de senha permanente recebida.");
        log.debug(USER_ID_LOG, userId);

        userPermanentPasswordService.setFirstAccessPassword(userId, temporaryPassword, newPassword);
    }

    @Override
    public void assignRole(String userId, UserRole role) {
        log.info("Facade: Solicitacao de atribuicao de role {} recebida", role);
        log.debug(USER_ID_LOG, userId);

        userRoleAssignmentService.assignRole(userId, role);
    }

    @Override
    public void removeRole(String userId, UserRole role) {
        log.info("Facade: Solicitacao de remocao de role {} recebida", role);
        log.debug(USER_ID_LOG, userId);

        userRoleRemoverService.removeRole(userId, role);
    }

    @Override
    public void setInitialPassword(String username, String newPassword) {
        log.info("Facade: Solicitacao de definicao de senha inicial recebida.");
        log.debug("username={}", username);

        userInitialPasswordService.setInitialPassword(username, newPassword);
    }

    @Override
    public void changePassword(String userId, String currentPassword, String newPassword) {
        log.info("Facade: Solicitacao de alteracao de senha recebida para userId={}", userId);

        userPasswordChangeService.changePassword(userId, currentPassword, newPassword);
    }
}
