package com.safralogic.backend.modules.sync.infrastructure.tombstone;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.soilanalysis.application.exception.SoilAnalysisBusinessException;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.adapter.SoilAnalysisPersistenceAdapter;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.mapper.SoilAnalysisPersistenceMapperImpl;
import com.safralogic.backend.modules.sync.application.service.SyncDeletionService;
import com.safralogic.backend.shared.util.BrazilDateTime;

/**
 * A exclusão definitiva do laudo grava a lápide do laudo e das camadas NA MESMA transação da exclusão:
 * se a exclusão falha, nenhuma lápide fica (o app não pode apagar do aparelho o que ainda existe no servidor).
 * Postgres de verdade (SQL nativo do INSERT ... SELECT e trigger para forçar a falha); pulado sem SYNC_PG_URL.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@EnabledIfEnvironmentVariable(named = "SYNC_PG_URL", matches = "jdbc:postgresql://.+")
@Import({ SoilAnalysisPersistenceAdapter.class, SoilAnalysisPersistenceMapperImpl.class, SyncDeletionService.class,
        SyncTombstoneAdapter.class, SoilAnalysisDeleteTombstoneTest.ClockConfig.class })
@Transactional(propagation = Propagation.NOT_SUPPORTED) // o adapter abre a própria transação, como em produção
class SoilAnalysisDeleteTombstoneTest {

    @TestConfiguration
    static class ClockConfig {
        @Bean
        Clock clock() {
            return Clock.system(BrazilDateTime.ZONE);
        }
    }

    @DynamicPropertySource
    static void postgres(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> System.getenv("SYNC_PG_URL"));
        registry.add("spring.datasource.username", () -> System.getenv("SYNC_PG_USER"));
        registry.add("spring.datasource.password", () -> System.getenv("SYNC_PG_PASSWORD"));
        registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
        registry.add("spring.jpa.database-platform", () -> "com.safralogic.backend.shared.infrastructure.persistence.ConvertedEnumWithoutCheckPostgreSQLDialect");
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "create-drop");
    }

    @Autowired private SoilAnalysisPersistenceAdapter adapter;
    @Autowired private JdbcTemplate jdbc;

    private long analysisId;
    private List<Long> layerIds;

    @BeforeEach
    void seed() {
        clean();
        long producer = jdbc.queryForObject("INSERT INTO producers (name, email, document, document_type, user_id, active)"
                + " VALUES ('p', 'p@x.com', 'd1', 'CPF', 'ana', true) RETURNING id", Long.class);
        long farm = jdbc.queryForObject("INSERT INTO farms (name, city, state, producer_id, user_id, active)"
                + " VALUES ('f', 'c', 'SP', ?, 'ana', true) RETURNING id", Long.class, producer);
        long field = jdbc.queryForObject("INSERT INTO fields (farm_id, identification, area, active)"
                + " VALUES (?, 't', 10, true) RETURNING id", Long.class, farm);
        analysisId = jdbc.queryForObject("INSERT INTO soil_analyses (field_id, file_name, object_key)"
                + " VALUES (?, 'l.pdf', 'k-1') RETURNING id", Long.class, field);
        layerIds = List.of(
                jdbc.queryForObject("INSERT INTO soil_analysis_layers (soil_analysis_id, row_index) VALUES (?, 0) RETURNING id",
                        Long.class, analysisId),
                jdbc.queryForObject("INSERT INTO soil_analysis_layers (soil_analysis_id, row_index) VALUES (?, 1) RETURNING id",
                        Long.class, analysisId));
    }

    @AfterEach
    void clean() {
        jdbc.execute("DROP TRIGGER IF EXISTS fail_delete ON soil_analyses");
        jdbc.execute("TRUNCATE sync_tombstones, soil_analysis_layers, soil_analyses, fields, farms, producers RESTART IDENTITY CASCADE");
    }

    private List<String> tombstones() {
        return jdbc.queryForList("SELECT entity || ':' || entity_id || ':' || owner_id FROM sync_tombstones ORDER BY id", String.class);
    }

    private boolean analysisExists() {
        return jdbc.queryForObject("SELECT count(*) FROM soil_analyses WHERE id = ?", Long.class, analysisId) == 1;
    }

    @Test
    void deletingTheReportRecordsTheTombstonesOfTheReportAndItsLayersWithTheOwner() {
        LocalDateTime before = LocalDateTime.now(BrazilDateTime.ZONE).minusSeconds(5);

        adapter.delete(analysisId);

        assertThat(analysisExists()).isFalse();
        assertThat(tombstones()).containsExactlyInAnyOrder(
                "soil-analyses:" + analysisId + ":ana",
                "soil-analysis-layers:" + layerIds.get(0) + ":ana",
                "soil-analysis-layers:" + layerIds.get(1) + ":ana");
        assertThat(jdbc.queryForObject("SELECT min(deleted_at) FROM sync_tombstones", LocalDateTime.class)).isAfter(before);
    }

    @Test
    void ifTheDeletionFailsNoTombstoneIsLeftBehind() {
        // força a falha do DELETE do laudo depois de as lápides terem sido gravadas
        jdbc.execute("CREATE OR REPLACE FUNCTION fail_delete() RETURNS trigger AS $$ BEGIN RAISE EXCEPTION 'falha forçada'; END; $$ LANGUAGE plpgsql");
        jdbc.execute("CREATE TRIGGER fail_delete BEFORE DELETE ON soil_analyses FOR EACH ROW EXECUTE FUNCTION fail_delete()");

        assertThatThrownBy(() -> adapter.delete(analysisId)).isInstanceOf(SoilAnalysisBusinessException.class);

        assertThat(analysisExists()).as("o laudo continua existindo").isTrue();
        assertThat(tombstones()).as("nenhuma lápide de linha viva").isEmpty();
    }
}
