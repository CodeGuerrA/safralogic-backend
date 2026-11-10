package com.safralogic.backend.modules.producer.application.validator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.producer.application.exception.ProducerBusinessException;
import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.producer.domain.enums.DocumentType;
import com.safralogic.backend.modules.producer.domain.port.ProducerExistencePort;

/** A checagem de duplicidade é sempre dentro da carteira do dono (userId), nunca do sistema inteiro. */
@ExtendWith(MockitoExtension.class)
class ProducerUniquenessValidatorsTest {

    @Mock
    private ProducerExistencePort existencePort;

    @InjectMocks
    private ProducerDocumentValidator documentValidator;

    @InjectMocks
    private ProducerEmailValidator emailValidator;

    @InjectMocks
    private ProducerDocumentUpdateValidator documentUpdateValidator;

    @InjectMocks
    private ProducerEmailUpdateValidator emailUpdateValidator;

    private Producer ownedBy(String userId) {
        return Producer.builder().id(7L).name("P").email("atual@x.com").document("hash-atual")
                .documentType(DocumentType.CPF).userId(userId).active(true).build();
    }

    @Test
    @DisplayName("Criar: documento ja existente na carteira do dono responde 409")
    void create_document_in_same_account_conflicts() {
        when(existencePort.existsByDocumentAndUserId("h", "agro-a")).thenReturn(true);

        assertThrows(ProducerBusinessException.class, () -> documentValidator.validate("h", "agro-a"));
    }

    @Test
    @DisplayName("Criar: mesmo documento na carteira de outro dono passa")
    void create_document_of_another_account_passes() {
        when(existencePort.existsByDocumentAndUserId("h", "agro-b")).thenReturn(false);

        assertEquals("h", documentValidator.validate("h", "agro-b"));
        verify(existencePort).existsByDocumentAndUserId("h", "agro-b");
    }

    @Test
    @DisplayName("Criar: e-mail ja existente na carteira do dono responde 409; de outro dono passa")
    void create_email_scoped_to_owner() {
        when(existencePort.existsByEmailAndUserId("a@x.com", "agro-a")).thenReturn(true);
        when(existencePort.existsByEmailAndUserId("a@x.com", "agro-b")).thenReturn(false);

        assertThrows(ProducerBusinessException.class, () -> emailValidator.validate("a@x.com", "agro-a"));
        assertEquals("a@x.com", emailValidator.validate("a@x.com", "agro-b"));
    }

    @Test
    @DisplayName("Editar: documento novo e conferido na carteira do dono do produtor")
    void update_document_checks_owner_of_the_producer() {
        when(existencePort.existsByDocumentAndUserId("novo", "agro-a")).thenReturn(true);

        assertThrows(ProducerBusinessException.class,
                () -> documentUpdateValidator.validate(ownedBy("agro-a"), "novo"));
    }

    @Test
    @DisplayName("Editar: documento igual ao atual nao consulta o banco")
    void update_same_document_skips_lookup() {
        documentUpdateValidator.validate(ownedBy("agro-a"), "hash-atual");

        verify(existencePort, never()).existsByDocumentAndUserId("hash-atual", "agro-a");
    }

    @Test
    @DisplayName("Editar: e-mail e normalizado e conferido na carteira do dono")
    void update_email_is_normalized_and_scoped() {
        when(existencePort.existsByEmailAndUserId("novo@x.com", "agro-a")).thenReturn(true);

        assertThrows(ProducerBusinessException.class,
                () -> emailUpdateValidator.validate(ownedBy("agro-a"), "  Novo@X.com "));
    }

    @Test
    @DisplayName("Editar: e-mail igual ao atual (mesmo com caixa e espacos) passa sem erro e sem consultar o banco")
    void update_same_email_passes_without_lookup() {
        emailUpdateValidator.validate(ownedBy("agro-a"), "  Atual@X.com ");

        verify(existencePort, never()).existsByEmailAndUserId("atual@x.com", "agro-a");
    }
}
