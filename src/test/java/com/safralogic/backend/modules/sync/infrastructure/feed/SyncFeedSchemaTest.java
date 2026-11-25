package com.safralogic.backend.modules.sync.infrastructure.feed;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;

import com.safralogic.backend.modules.sync.domain.enums.SyncEntity;
import com.safralogic.backend.modules.sync.domain.model.SyncPosition;

/**
 * O feed é SQL nativo com o nome de tabela e de coluna de cada módulo escrito à mão em {@link SyncFeedSource}.
 * Renomear uma coluna no módulo dono não dá erro de compilação aqui. Este teste roda a consulta de cada
 * entidade contra o esquema que o Hibernate gera das entidades atuais: nome que não existe mais falha no
 * build. A regra de posse (quem enxerga o quê) continua provada no SyncFeedPostgresTest, com Postgres.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
// Colunas jsonb do laudo e do cálculo: no H2, um domínio equivalente (senão a tabela nem é criada).
@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:syncfeedschema;DB_CLOSE_DELAY=-1;"
        + "INIT=CREATE DOMAIN IF NOT EXISTS JSONB AS JSON")
@Import(NativeSyncChangeFeedAdapter.class)
class SyncFeedSchemaTest {

    private static final SyncPosition START = new SyncPosition(LocalDateTime.of(1969, 12, 31, 0, 0), 0L);

    @Autowired
    private NativeSyncChangeFeedAdapter feed;

    @ParameterizedTest
    @EnumSource(SyncEntity.class)
    void theFeedQueryOfEveryEntity_runsOnTheCurrentSchema(SyncEntity entity) {
        assertThat(feed.fetchAfter(entity, "ninguem", START, 10)).isEmpty();
    }
}
