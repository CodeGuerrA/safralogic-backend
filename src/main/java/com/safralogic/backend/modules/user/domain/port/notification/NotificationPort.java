package com.safralogic.backend.modules.user.domain.port.notification;

/**
 * Port para operações de notificação de usuários.
 * Consolida todos os tipos de notificação em uma única interface.
 */
public interface NotificationPort extends
        WelcomeNotificationPort,
        RecoveryCodeNotificationPort,
        EmailChangeNotificationPort {
}
