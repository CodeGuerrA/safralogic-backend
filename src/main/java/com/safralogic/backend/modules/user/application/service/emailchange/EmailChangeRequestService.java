package com.safralogic.backend.modules.user.application.service.emailchange;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.user.application.exception.UserBusinessException;
import com.safralogic.backend.modules.user.application.service.auth.UserAuthenticator;
import com.safralogic.backend.modules.user.application.service.user.UserFinderService;
import com.safralogic.backend.modules.user.application.validator.EmailUpdateValidator;
import com.safralogic.backend.modules.user.domain.dto.PendingEmailChange;
import com.safralogic.backend.modules.user.domain.entity.User;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.modules.user.domain.port.emailchange.EmailChangePort;
import com.safralogic.backend.modules.user.domain.port.notification.EmailChangeNotificationPort;
import com.safralogic.backend.modules.user.domain.service.EmailChangeToken;
import com.safralogic.backend.modules.user.domain.service.EmailNormalizer;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Pede a troca de e-mail da própria conta (OWASP, "Changing A User's Registered Email Address"):
 * reautentica com a senha atual, guarda o endereço novo como PENDENTE, envia o link de confirmação
 * ao endereço novo e um aviso, com link de cancelamento, ao antigo. Nada muda no Keycloak nem no
 * banco aqui: o e-mail antigo segue valendo para login e recuperação até a confirmação.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EmailChangeRequestService {

    public static final Duration VALIDITY = Duration.ofHours(1);

    private final UserFinderService userFinder;
    private final UserAuthenticator userAuthenticator;
    private final EmailUpdateValidator emailUpdateValidator;
    private final EmailChangePort emailChangePort;
    private final EmailChangeNotificationPort notificationPort;
    private final Clock clock;

    public PendingEmailChange request(String userId, String rawNewEmail, String currentPassword) {
        log.info("Pedido de troca de e-mail: userId={}", userId);
        User user = userFinder.findById(userId);

        verifyCurrentPassword(user, currentPassword);

        String newEmail = EmailNormalizer.normalize(rawNewEmail);
        emailUpdateValidator.validate(user, newEmail);

        String confirmToken = EmailChangeToken.generate();
        String cancelToken = EmailChangeToken.generate();
        PendingEmailChange pending = new PendingEmailChange(
                userId,
                newEmail,
                EmailChangeToken.hash(confirmToken),
                EmailChangeToken.hash(cancelToken),
                Instant.now(clock).plus(VALIDITY));
        emailChangePort.save(pending, VALIDITY);

        notificationPort.sendEmailChangeConfirmation(user, newEmail, confirmToken, VALIDITY);
        notificationPort.sendEmailChangeNotice(user, newEmail, cancelToken, VALIDITY);
        return pending;
    }

    public Optional<PendingEmailChange> findPending(String userId) {
        return emailChangePort.findByUser(userId)
                .filter(pending -> pending.expiresAt().isAfter(Instant.now(clock)));
    }

    /**
     * A prova é a senha no próprio Keycloak, a mesma da troca de senha. Só a recusa das credenciais
     * vira o erro da troca (400, não 401: o 401 faria o portal achar que a sessão acabou); falha do
     * Keycloak ou troca de senha obrigatória seguem como são.
     */
    private void verifyCurrentPassword(User user, String currentPassword) {
        try {
            userAuthenticator.authenticate(user.getEmail(), currentPassword);
        } catch (UserBusinessException e) {
            if (e.getUserErrorCode() == UserErrorCode.AUTHENTICATION_FAILED) {
                log.warn("Troca de e-mail recusada: senha atual não confere, userId={}", user.getKeycloakId());
                throw new UserBusinessException(UserErrorCode.EMAIL_CHANGE_WRONG_PASSWORD,
                        "Senha atual não confere ao pedir a troca de e-mail", user.getKeycloakId());
            }
            throw e;
        }
    }
}
