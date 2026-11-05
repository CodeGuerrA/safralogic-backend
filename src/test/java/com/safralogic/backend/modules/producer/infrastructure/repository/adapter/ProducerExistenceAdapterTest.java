package com.safralogic.backend.modules.producer.infrastructure.repository.adapter;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

import com.safralogic.backend.SafraLogicBackendApplication;
import com.safralogic.backend.modules.producer.domain.enums.DocumentType;
import com.safralogic.backend.modules.producer.infrastructure.repository.ProducerRepository;
import com.safralogic.backend.modules.producer.infrastructure.repository.entity.ProducerJpaEntity;

/**
 * Document and e-mail are UNIQUE across the whole table, including soft-deleted
 * rows (active=false). The existence check must see them too, otherwise the
 * INSERT fails with a duplicate-key error (HTTP 500) instead of a business 409.
 */
@DataJpaTest
@Import({ SafraLogicBackendApplication.class, ProducerExistenceAdapter.class })
class ProducerExistenceAdapterTest {

    @Autowired
    private ProducerExistenceAdapter existenceAdapter;

    @Autowired
    private ProducerRepository repository;

    @Autowired
    private EntityManager entityManager;

    private void saveProducer(String email, String document, boolean active) {
        repository.save(ProducerJpaEntity.builder()
                .name("Produtor Teste")
                .email(email)
                .document(document)
                .documentType(DocumentType.CPF)
                .userId("user-1")
                .active(active)
                .build());
        entityManager.flush();
        entityManager.clear();
    }

    @Test
    @DisplayName("Documento de produtor excluído continua contando como já cadastrado")
    void should_report_document_of_inactive_producer_as_existing() {
        saveProducer("excluido@test.com", "hash-doc-inativo", false);

        assertTrue(existenceAdapter.existsByDocument("hash-doc-inativo"));
    }

    @Test
    @DisplayName("E-mail de produtor excluído continua contando como já cadastrado")
    void should_report_email_of_inactive_producer_as_existing() {
        saveProducer("excluido@test.com", "hash-doc-inativo", false);

        assertTrue(existenceAdapter.existsByEmail("excluido@test.com"));
    }

    @Test
    @DisplayName("Documento e e-mail de produtor ativo contam como já cadastrados")
    void should_report_active_producer_as_existing() {
        saveProducer("ativo@test.com", "hash-doc-ativo", true);

        assertTrue(existenceAdapter.existsByDocument("hash-doc-ativo"));
        assertTrue(existenceAdapter.existsByEmail("ativo@test.com"));
    }

    @Test
    @DisplayName("Valores inexistentes não contam como cadastrados")
    void should_not_report_unknown_values() {
        assertFalse(existenceAdapter.existsByDocument("nao-existe"));
        assertFalse(existenceAdapter.existsByEmail("nao-existe@test.com"));
    }
}
