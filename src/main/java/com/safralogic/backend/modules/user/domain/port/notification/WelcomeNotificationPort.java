package com.safralogic.backend.modules.user.domain.port.notification;

import com.safralogic.backend.modules.user.domain.entity.User;

public interface WelcomeNotificationPort {

    void sendWelcomeNotification(User user, String temporaryPassword);
}
