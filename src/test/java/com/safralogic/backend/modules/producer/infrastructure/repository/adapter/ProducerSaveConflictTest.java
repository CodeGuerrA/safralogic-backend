package com.safralogic.backend.modules.producer.infrastructure.repository.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.producer.application.exception.ProducerBusinessException;
import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.producer.domain.enums.ProducerErrorCode;
import com.safralogic.backend.modules.producer.infrastructure.repository.ProducerRepository;
import com.safralogic.backend.modules.producer.infrastructure.repository.mapper.ProducerPersistenceMapper;
import com.safralogic.backend.shared.sync.IfMatchPrecondition;

/** Duplicata barrada pelo banco é recusa do pedido, não falha do servidor: o app para o envio em vez de repetir. */
@ExtendWith(MockitoExtension.class)
class ProducerSaveConflictTest {

    @Mock
    private ProducerRepository producerRepository;
    @Mock
    private ProducerPersistenceMapper mapper;
    @Mock
    private IfMatchPrecondition ifMatch;

    @InjectMocks
    private ProducerPersistenceAdapter adapter;

    private void databaseRefuses(String detail) {
        when(producerRepository.saveAndFlush(any())).thenThrow(
                new DataIntegrityViolationException("could not execute statement", new RuntimeException(detail)));
    }

    @Test
    void save_duplicateDocumentInDatabase_respondeConflito() {
        databaseRefuses("ERROR: duplicate key value violates unique constraint \"uk_old\" Detail: Key (document)=(abc) already exists.");

        assertThatThrownBy(() -> adapter.save(Producer.builder().build()))
                .isInstanceOfSatisfying(ProducerBusinessException.class, e -> {
                    assertThat(e.getProducerErrorCode()).isEqualTo(ProducerErrorCode.DOCUMENT_ALREADY_EXISTS);
                    assertThat(e.getHttpStatus()).isEqualTo(HttpStatus.CONFLICT);
                });
    }

    @Test
    void save_duplicateEmailInDatabase_respondeConflito() {
        databaseRefuses("ERROR: duplicate key value violates unique constraint \"uk_old\" Detail: Key (email)=(a@b.c) already exists.");

        assertThatThrownBy(() -> adapter.save(Producer.builder().build()))
                .isInstanceOfSatisfying(ProducerBusinessException.class,
                        e -> assertThat(e.getProducerErrorCode()).isEqualTo(ProducerErrorCode.EMAIL_ALREADY_EXISTS));
    }
}
