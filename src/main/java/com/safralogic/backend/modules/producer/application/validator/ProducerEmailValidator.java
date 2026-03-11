package com.safralogic.backend.modules.producer.application.validator;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.producer.application.exception.ProducerBusinessException;
import com.safralogic.backend.modules.producer.domain.enums.ProducerErrorCode;
import com.safralogic.backend.modules.producer.domain.port.ProducerExistencePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class ProducerEmailValidator {

    private final ProducerExistencePort producerExistencePort;

    public String validate(String email) {
        log.debug("Validando email: {}", email);
        if (producerExistencePort.existsByEmail(email)) {
            throw new ProducerBusinessException(ProducerErrorCode.EMAIL_ALREADY_EXISTS, "Email já cadastrado", email);
        } else {
            return email;
        }
    }
}
