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
    public boolean existsByEmail(String email) {
        log.debug("Verificando existência de produtor com email={}", email);
        try {
            return producerRepository.existsByEmail(email);
        } catch (DataAccessException e) {
            log.error("Erro ao verificar existência de produtor com email={}: {}", email, e.getMessage(), e);
            throw new ProducerBusinessException(ProducerErrorCode.PRODUCER_READ_FAILED,
                    "Erro técnico ao verificar existência de produtor", email, e);
        }
    }

    @Override
    public boolean existsByDocument(String document) {
        log.debug("Verificando existência de produtor com documento={}", document);
        try {
            return producerRepository.existsByDocument(document);
        } catch (DataAccessException e) {
            log.error("Erro ao verificar existência de produtor com documento={}: {}", document, e.getMessage(), e);
            throw new ProducerBusinessException(ProducerErrorCode.PRODUCER_READ_FAILED,
                    "Erro técnico ao verificar existência de produtor por documento", document, e);
        }
    }
}
