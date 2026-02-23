package com.safralogic.backend.modules.user.application.exception;

import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;

import org.springframework.http.HttpStatus;

public class UserNotFoundException extends UserException {

    public UserNotFoundException(Long userId) {
        super(UserErrorCode.USER_NOT_FOUND.getMessageKey(), "Usuario nao encontrado", HttpStatus.NOT_FOUND, userId);
    }

    public UserNotFoundException(String email) {
        super(UserErrorCode.USER_NOT_FOUND.getMessageKey(), "Usuario nao encontrado", HttpStatus.NOT_FOUND, email);
    }
}
