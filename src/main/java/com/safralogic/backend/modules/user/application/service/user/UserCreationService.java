package com.safralogic.backend.modules.user.application.service.user;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.user.application.validator.UserEmailValidator;
import com.safralogic.backend.modules.user.domain.dto.CreateUserDomainRequest;
import com.safralogic.backend.modules.user.domain.entity.User;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserCreationService {

    private final UsernameGeneratorAppService usernameGeneratorAppService;
    private final UserEmailValidator userEmailValidator;

    public User create(CreateUserDomainRequest request) {
        log.info("Iniciando criação de usuário");
        log.debug("Detalhes de criação: email={}", request.email());

        String normalizedEmail = userEmailValidator.validateEmail(request.email());

        String username = usernameGeneratorAppService.generate(request.firstName(), request.lastName());

        User user = User.builder()
                .username(username)
                .email(normalizedEmail)
                // O nome fica como foi digitado (só aparado): acento, espaço e hífen são parte dele. A
                // sanitização é do username, que o UsernameGeneratorAppService faz.
                .firstName(request.firstName().trim())
                .lastName(request.lastName().trim())
                .build();

        log.debug("Entidade User criada: username={}", username);
        return user;
    }
}
