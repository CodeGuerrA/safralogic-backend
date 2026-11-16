package com.safralogic.backend.modules.user.domain.port.notification;

import java.time.Duration;

import com.safralogic.backend.modules.user.domain.entity.User;

public interface EmailChangeNotificationPort {

    /** Link para confirmar a troca, enviado ao endereço NOVO. */
    void sendEmailChangeConfirmation(User user, String newEmail, String confirmToken, Duration validity);

    /** Aviso ao endereço ANTIGO: houve um pedido de troca, e um link para cancelar se não foi a pessoa. */
    void sendEmailChangeNotice(User user, String newEmail, String cancelToken, Duration validity);
}
