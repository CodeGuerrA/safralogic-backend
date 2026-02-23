package com.safralogic.backend.modules.user.domain.port.notification;

import com.safralogic.backend.modules.user.domain.entity.User;

public interface RecoveryCodeNotificationPort {

    void sendRecoveryCodeNotification(User user, String recoveryCode);
}
