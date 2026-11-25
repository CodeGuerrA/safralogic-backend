package com.safralogic.backend.modules.producer.infrastructure.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import com.safralogic.backend.SafraLogicBackendApplication;
import com.safralogic.backend.modules.producer.domain.enums.DocumentType;
import com.safralogic.backend.modules.producer.infrastructure.repository.entity.ProducerJpaEntity;

/**
 * A consulta nativa de existência (só entre os ativos) no Postgres de verdade, que o H2 só imita, e a
 * ausência das constraints que valiam para o excluído. Pulado sem SYNC_PG_URL (não rodou ao escrever isto).
 * Banco novo: as constraints antigas de um banco existente só saem pelo script
 * docs/sql/2026-11-producer-unique-among-active.sql.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@EnabledIfEnvironmentVariable(named = "SYNC_PG_URL", matches = "jdbc:postgresql://.+")
@Import(SafraLogicBackendApplication.class)
class ProducerUniquePerAccountPostgresTest {

    @DynamicPropertySource
    static void postgres(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> System.getenv("SYNC_PG_URL"));
        registry.add("spring.datasource.username", () -> System.getenv("SYNC_PG_USER"));
        registry.add("spring.datasource.password", () -> System.getenv("SYNC_PG_PASSWORD"));
        registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "update");
        registry.add("spring.jpa.properties.hibernate.dialect", () -> "com.safralogic.backend.shared.infrastructure.persistence.ConvertedEnumWithoutCheckPostgreSQLDialect");
    }

    @Autowired
    private ProducerRepository repository;

    @Autowired
    private JdbcTemplate jdbc;

    private ProducerJpaEntity producer(String userId, String email, String document) {
        return ProducerJpaEntity.builder().name("P").email(email).document(document)
                .documentType(DocumentType.CPF).userId(userId).build();
    }

    @Test
    void doesNotCreateUniquenessThatCoversDeletedProducers_andChecksAmongActiveOnly() {
        List<String> names = jdbc.queryForList(
                "select conname from pg_constraint where conrelid = 'producers'::regclass and contype = 'u'",
                String.class);
        // A unicidade por conta entre os ativos é índice parcial de docs/sql/2026-11-producer-unique-among-active.sql
        // (o Hibernate não o cria); as constraints antigas, que valiam para os excluídos, não existem mais no mapeamento.
        assertThat(names).doesNotContain("uk_producers_user_document", "uk_producers_user_email");

        repository.saveAndFlush(producer("agro-a", "pg-a@fazenda.com", "pg-hash-cpf"));
        repository.saveAndFlush(producer("agro-b", "pg-a@fazenda.com", "pg-hash-cpf"));

        assertThat(repository.existsByDocumentAndUserId("pg-hash-cpf", "agro-a")).isTrue();
        assertThat(repository.existsByDocumentAndUserId("pg-hash-cpf", "agro-c")).isFalse();

        jdbc.update("update producers set active = false where user_id = 'agro-a'");
        assertThat(repository.existsByDocumentAndUserId("pg-hash-cpf", "agro-a")).isFalse();
        assertThat(repository.existsByEmailAndUserId("pg-a@fazenda.com", "agro-a")).isFalse();
    }
}
