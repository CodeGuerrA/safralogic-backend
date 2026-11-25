package com.safralogic.backend.modules.user.infrastructure.repository.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * A leitura do pedido é JDBC puro e roda em todo refresh de quem pediu limpeza: precisa
 * funcionar no tipo real da coluna, que o H2 não reproduz. Pulado sem SYNC_PG_URL.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@EnabledIfEnvironmentVariable(named = "SYNC_PG_URL", matches = "jdbc:postgresql://.+")
@Import(RemoteWipePersistenceAdapter.class)
class RemoteWipePostgresTest {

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
    private RemoteWipePersistenceAdapter adapter;

    @Test
    void readsTheInstantThatWasRecorded_inTheRealColumnType() {
        Instant requested = Instant.parse("2026-11-05T14:30:15.123456Z").truncatedTo(ChronoUnit.MICROS);

        adapter.request("kc-postgres", requested);

        assertThat(adapter.latestRequest("kc-postgres")).contains(requested);
        assertThat(adapter.latestRequest("kc-sem-pedido")).isEmpty();
    }
}
