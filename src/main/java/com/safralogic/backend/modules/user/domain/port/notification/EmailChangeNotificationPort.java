package com.safralogic.backend.modules.user.domain.port.notification;

import java.time.Duration;

import com.safralogic.backend.modules.user.domain.entity.User;

public interface EmailChangeNotificationPort {

    /** Link para confirmar a troca, enviado ao endereço NOVO. */
    void sendEmailChangeConfirmation(User user, String newEmail, String confirmToken, Duration validity);

    /**
     * E-mail ao endereço ATUAL, com o link para confirmar a troca e o "não fui eu" (cancela). Sem MFA,
     * a troca só acontece com a confirmação nos dois endereços (OWASP).
     */
    void sendEmailChangeCurrentAddressConfirmation(User user, String newEmail, String confirmToken,
            String cancelToken, Duration validity);
}
