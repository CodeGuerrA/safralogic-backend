package com.safralogic.backend.modules.user.application.exception;

import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import lombok.Getter;

import org.springframework.http.HttpStatus;

@Getter
public class UserPasswordChangeRequiredException extends UserException {

    public UserPasswordChangeRequiredException(String message, String username) {
        super(UserErrorCode.MANDATORY_PASSWORD_CHANGE.getMessageKey(), message, HttpStatus.PRECONDITION_REQUIRED,
                username);
    }
}
