package com.safralogic.backend.modules.user.application.service.user;

import java.util.List;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.user.application.validator.UsernameGeneratorValidator;
import com.safralogic.backend.modules.user.domain.port.persistence.UserFindPort;
import com.safralogic.backend.modules.user.domain.service.UsernameGenerator;
import com.safralogic.backend.shared.util.StringSanitizer;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class UsernameGeneratorAppService {

    private final UserFindPort userFindPort;
    private final StringSanitizer stringSanitizer;
    private final UsernameGenerator usernameGenerator; // domain service puro
    private final UsernameGeneratorValidator usernameGeneratorValidator;

    public String generate(String firstName, String lastName) {
        log.debug("Gerando username para firstName={}, lastName={}", firstName, lastName);

        String sanitizedFirstName = stringSanitizer.sanitize(firstName);
        String sanitizedLastName = stringSanitizer.sanitize(lastName);

        usernameGeneratorValidator.validate(sanitizedFirstName, sanitizedLastName);

        String baseUsername = (sanitizedFirstName + "." + sanitizedLastName).toLowerCase();
        List<String> existingUsernames = userFindPort.findUsernamesByBaseUsername(baseUsername);

        String generatedUsername = usernameGenerator.generateUniqueUsername(baseUsername, existingUsernames);
        log.debug("Username gerado com sucesso: {}", generatedUsername);
        return generatedUsername;
    }
}
