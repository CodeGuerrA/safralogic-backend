package com.safralogic.backend.modules.user.application.validator;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.user.application.exception.UserPasswordException;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class UserPasswordValidator {

    public void validatePasswordChange(String currentPassword, String newPassword, String userEmail) {
        if (currentPassword.equals(newPassword)) {
            throw new UserPasswordException(
                    UserErrorCode.PASSWORD_SAME_AS_CURRENT,
                    "A nova senha deve ser diferente da senha atual.",
                    userEmail);
        }
    }
}
