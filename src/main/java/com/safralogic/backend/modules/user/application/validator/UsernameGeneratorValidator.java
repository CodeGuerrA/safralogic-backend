package com.safralogic.backend.modules.user.application.validator;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.user.application.exception.UserGenerationException;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;

@Component
public class UsernameGeneratorValidator {

    public void validate(String firstName, String lastName) {
        if (firstName == null || firstName.trim().isEmpty() || lastName == null || lastName.trim().isEmpty()) {
            throw new UserGenerationException(UserErrorCode.USER_GENERATION_INVALID_NAME,
                    "Nome ou sobrenome inválidos para gerar username", (String) null);
        }
    }
}
