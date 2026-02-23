package com.safralogic.backend.modules.user.application.service.user;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.user.application.validator.UserEmailValidator;
import com.safralogic.backend.modules.user.domain.entity.User;
import com.safralogic.backend.modules.user.domain.service.NameNormalizer;
import com.safralogic.backend.modules.user.domain.util.EmailNormalizer;
import com.safralogic.backend.shared.util.StringSanitizer;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserCreationService {

    private final UsernameGeneratorAppService usernameGeneratorAppService;
    private final StringSanitizer stringSanitizer;
    private final NameNormalizer nameNormalizer;
    private final UserEmailValidator userEmailValidator;

    public User create(String email, String firstName, String lastName) {
        log.info("Iniciando criação de usuário");
        log.debug("Detalhes de criação: email={}", email);

        String normalizedEmail = EmailNormalizer.normalize(email);
        userEmailValidator.validateEmailNotExists(normalizedEmail);

        String username = usernameGeneratorAppService.generate(firstName, lastName);

        User user = User.builder()
                .username(username)
                .email(normalizedEmail)
                .firstName(nameNormalizer.toTitleCase(stringSanitizer.sanitize(firstName)))
                .lastName(nameNormalizer.toTitleCase(stringSanitizer.sanitize(lastName)))
                .build();

        log.info("Entidade User criada: username={}", username);
        return user;
    }
}
