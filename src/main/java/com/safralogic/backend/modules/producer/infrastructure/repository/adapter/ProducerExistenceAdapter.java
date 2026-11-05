package com.safralogic.backend.modules.producer.infrastructure.repository.adapter;

import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.producer.application.exception.ProducerBusinessException;
import com.safralogic.backend.modules.producer.domain.enums.ProducerErrorCode;
import com.safralogic.backend.modules.producer.domain.port.ProducerExistencePort;
import com.safralogic.backend.modules.producer.infrastructure.repository.ProducerRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@RequiredArgsConstructor
@Component
@Slf4j
public class ProducerExistenceAdapter implements ProducerExistencePort {
    private final ProducerRepository producerRepository;

    @Override
    public boolean existsByEmailAndUserId(String email, String userId) {
        log.debug("Verificando existência de produtor com email={}, userId={}", email, userId);
        try {
            return producerRepository.existsByEmailAndUserId(email, userId);
        } catch (DataAccessException e) {
            log.error("Erro ao verificar existência de produtor com email={}: {}", email, e.getMessage(), e);
            throw new ProducerBusinessException(ProducerErrorCode.PRODUCER_READ_FAILED,
                    "Erro técnico ao verificar existência de produtor", email, e);
        }
    }

    @Override
    public boolean existsByDocumentAndUserId(String document, String userId) {
        log.debug("Verificando existência de produtor com documento={}, userId={}", document, userId);
        try {
            return producerRepository.existsByDocumentAndUserId(document, userId);
        } catch (DataAccessException e) {
            log.error("Erro ao verificar existência de produtor com documento={}: {}", document, e.getMessage(), e);
            throw new ProducerBusinessException(ProducerErrorCode.PRODUCER_READ_FAILED,
                    "Erro técnico ao verificar existência de produtor por documento", document, e);
        }
    }
}
