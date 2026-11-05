package com.safralogic.backend.modules.producer.infrastructure.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;

import com.safralogic.backend.SafraLogicBackendApplication;
import com.safralogic.backend.modules.producer.domain.enums.DocumentType;
import com.safralogic.backend.modules.producer.infrastructure.repository.entity.ProducerJpaEntity;

/**
 * CPF/CNPJ e e-mail de produtor são únicos POR CONTA (user_id), não no sistema inteiro: dois
 * agrônomos podem cadastrar o mesmo produtor, cada um na sua carteira.
 */
@DataJpaTest
@Import(SafraLogicBackendApplication.class)
class ProducerUniquePerAccountTest {

    @Autowired
    private ProducerRepository repository;

    @Autowired
    private EntityManager entityManager;

    private ProducerJpaEntity producer(String userId, String email, String document, boolean active) {
        return ProducerJpaEntity.builder()
                .name("Produtor Teste")
                .email(email)
                .document(document)
                .documentType(DocumentType.CPF)
                .userId(userId)
                .active(active)
                .build();
    }

    private void saveAndFlush(ProducerJpaEntity entity) {
        repository.saveAndFlush(entity);
        entityManager.clear();
    }

    @Test
    @DisplayName("Duas contas podem ter o mesmo CPF e o mesmo e-mail, cada uma com o seu produtor")
    void should_allow_same_document_and_email_in_different_accounts() {
        saveAndFlush(producer("agro-a", "joao@fazenda.com", "hash-cpf", true));
        saveAndFlush(producer("agro-b", "joao@fazenda.com", "hash-cpf", true));

        assertThat(repository.findByUserId("agro-a")).hasSize(1);
        assertThat(repository.findByUserId("agro-b")).hasSize(1);
    }

    @Test
    @DisplayName("Cada conta enxerga so o seu produtor, mesmo com CPF igual")
    void should_not_leak_across_accounts_with_same_document() {
        saveAndFlush(producer("agro-a", "a@fazenda.com", "hash-cpf", true));
        saveAndFlush(producer("agro-b", "b@fazenda.com", "hash-cpf", true));
        Long idOfA = repository.findByUserId("agro-a").get(0).getId();

        assertThat(repository.findByIdAndUserId(idOfA, "agro-b")).isEmpty();
        assertThat(repository.findByIdAndUserId(idOfA, "agro-a")).isPresent();
        assertThat(repository.search("agro-b", "Produtor", org.springframework.data.domain.Pageable.unpaged())
                .getContent()).extracting(ProducerJpaEntity::getEmail).containsExactly("b@fazenda.com");
    }

    @Test
    @DisplayName("Na mesma conta o CPF continua unico")
    void should_reject_same_document_in_same_account() {
        saveAndFlush(producer("agro-a", "um@fazenda.com", "hash-cpf", true));

        assertThatThrownBy(() -> saveAndFlush(producer("agro-a", "dois@fazenda.com", "hash-cpf", true)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("Na mesma conta o e-mail continua unico")
    void should_reject_same_email_in_same_account() {
        saveAndFlush(producer("agro-a", "um@fazenda.com", "hash-1", true));

        assertThatThrownBy(() -> saveAndFlush(producer("agro-a", "um@fazenda.com", "hash-2", true)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("Produtor excluido da propria conta ainda ocupa o CPF dela (a checagem responde ja cadastrado)")
    void should_keep_deleted_producer_document_reserved_for_its_owner_only() {
        saveAndFlush(producer("agro-a", "ex@fazenda.com", "hash-cpf", false));

        assertThat(repository.existsByDocumentAndUserId("hash-cpf", "agro-a")).isTrue();
        assertThat(repository.existsByDocumentAndUserId("hash-cpf", "agro-b")).isFalse();
        assertThat(repository.existsByEmailAndUserId("ex@fazenda.com", "agro-a")).isTrue();
        assertThat(repository.existsByEmailAndUserId("ex@fazenda.com", "agro-b")).isFalse();
    }
}
