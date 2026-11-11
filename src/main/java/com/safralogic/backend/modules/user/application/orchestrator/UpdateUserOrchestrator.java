package com.safralogic.backend.modules.user.application.orchestrator;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.user.application.service.user.UserEmailUpdateService;
import com.safralogic.backend.modules.user.application.service.user.UserFinderService;
import com.safralogic.backend.modules.user.application.validator.EmailUpdateValidator;
import com.safralogic.backend.modules.user.domain.entity.User;
import com.safralogic.backend.modules.user.domain.port.identity.IdentityProviderPort;
import com.safralogic.backend.modules.user.domain.service.EmailNormalizer;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class UpdateUserOrchestrator {

    private final UserFinderService userFinder;
    private final EmailUpdateValidator emailUpdateValidator;
    private final UserEmailUpdateService userUpdate;
    private final IdentityProviderPort identityProviderPort;

    @Transactional
    public User execute(String userId, String rawEmail) {
        // Mesma forma gravada no cadastro (minúsculas, sem espaços): a checagem de duplicidade compara igualdade.
        String email = EmailNormalizer.normalize(rawEmail);

        // Busca e valida a existência do usuário
        User user = userFinder.findById(userId);
        String previousEmail = user.getEmail();

        // Valida regras de negócio do email
        emailUpdateValidator.validate(user, email);

        // Atualiza no provedor de identidade primeiro (operação externa)
        identityProviderPort.updateUser(user.getKeycloakId(), email);

        try {
            // Atualiza no banco de dados
            User updatedUser = userUpdate.updateEmail(userId, email);

            log.info("Email do usuário atualizado com sucesso: userId={}", userId);
            return updatedUser;

        } catch (RuntimeException ex) {
            // Qualquer falha, não só BusinessException: o Keycloak já tem o e-mail novo e o banco não.
            log.error("Falha ao atualizar email no banco, revertendo Keycloak: userId={}", userId, ex);
            // Compensação que falha não pode esconder a causa original: é registrada e anexada como suprimida.
            try {
                identityProviderPort.updateUser(user.getKeycloakId(), previousEmail);
            } catch (RuntimeException compensationFailure) {
                log.error("Reversão do e-mail no Keycloak falhou, os dois lados podem estar diferentes: userId={}",
                        userId, compensationFailure);
                ex.addSuppressed(compensationFailure);
            }
            throw ex;
        }
    }
}
