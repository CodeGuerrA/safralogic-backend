package com.safralogic.backend.modules.producer.application.validator;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.producer.application.exception.ProducerBusinessException;
import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.producer.domain.enums.ProducerErrorCode;
import com.safralogic.backend.modules.producer.domain.port.ProducerExistencePort;
import com.safralogic.backend.modules.user.domain.service.EmailNormalizer;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class ProducerEmailUpdateValidator {
    private final ProducerExistencePort producerExistencePort;

    public void validate(Producer producer, String newEmail) {
        String normalizedEmail = EmailNormalizer.normalize(newEmail);

        if (producer.getEmail().equals(normalizedEmail)) {
            log.warn("Validacao falhou: email inalterado para userId={}", producer.getId());
            throw new ProducerBusinessException(
                    ProducerErrorCode.EMAIL_UNCHANGED,
                    "O novo email é igual ao email atual",
                    normalizedEmail);
        }

        if (producerExistencePort.existsByEmailAndUserId(normalizedEmail, producer.getUserId())) {
            log.warn("Validacao falhou: email ja cadastrado no sistema");
            throw new ProducerBusinessException(
                    ProducerErrorCode.EMAIL_ALREADY_EXISTS,
                    "Email já cadastrado na sua carteira",
                    normalizedEmail);
        }
    }
}
