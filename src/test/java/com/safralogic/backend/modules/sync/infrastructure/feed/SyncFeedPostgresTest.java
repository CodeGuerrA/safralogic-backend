package com.safralogic.backend.modules.sync.infrastructure.feed;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import com.safralogic.backend.modules.agrilibrary.infrastructure.repository.adapter.AgriLibraryLookupAdapter;
import com.safralogic.backend.modules.farm.infrastructure.repository.adapter.FarmCountsByProducerAdapter;
import com.safralogic.backend.modules.farm.infrastructure.repository.mapper.FarmFieldCountEnricher;
import com.safralogic.backend.modules.field.infrastructure.repository.adapter.FieldCountsByFarmAdapter;
import com.safralogic.backend.modules.producer.infrastructure.repository.mapper.ProducerFarmCountEnricher;
import com.safralogic.backend.modules.visit.infrastructure.repository.mapper.VisitLibraryNameEnricher;
import com.safralogic.backend.modules.agrilibrary.infrastructure.config.AgriculturalLibrarySyncConfig;
import com.safralogic.backend.modules.agrocalculator.infrastructure.config.SoilCalculationSyncConfig;
import com.safralogic.backend.modules.cycle.infrastructure.config.CycleSyncConfig;
import com.safralogic.backend.modules.farm.infrastructure.config.FarmSyncConfig;
import com.safralogic.backend.modules.field.infrastructure.config.FieldSyncConfig;
import com.safralogic.backend.modules.operation.infrastructure.config.OperationSyncConfig;
import com.safralogic.backend.modules.producer.infrastructure.config.ProducerSyncConfig;
import com.safralogic.backend.modules.reports.infrastructure.config.ReportSyncConfig;
import com.safralogic.backend.modules.soilanalysis.infrastructure.config.SoilAnalysisSyncConfig;
import com.safralogic.backend.modules.visit.infrastructure.config.VisitSyncConfig;
import com.safralogic.backend.modules.agrilibrary.api.mapper.AgriculturalLibraryMapperImpl;
import com.safralogic.backend.modules.agrilibrary.infrastructure.repository.mapper.AgriculturalLibraryPersistenceMapperImpl;
import com.safralogic.backend.modules.agrocalculator.infrastructure.repository.mapper.SoilCalculationPersistenceMapperImpl;
import com.safralogic.backend.modules.cycle.api.mapper.CycleApiMapperImpl;
import com.safralogic.backend.modules.cycle.infrastructure.repository.mapper.CyclePersistenceMapperImpl;
import com.safralogic.backend.modules.farm.api.mapper.FarmApiMapperImpl;
import com.safralogic.backend.modules.farm.infrastructure.repository.mapper.FarmPersistenceMapperImpl;
import com.safralogic.backend.modules.field.api.mapper.FieldApiMapperImpl;
import com.safralogic.backend.modules.field.infrastructure.repository.mapper.FieldPersistenceMapperImpl;
import com.safralogic.backend.modules.operation.api.mapper.OperationApiMapperImpl;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationPersistenceMapperImpl;
import com.safralogic.backend.modules.producer.api.mapper.ProducerApiMapperImpl;
import com.safralogic.backend.modules.producer.infrastructure.repository.mapper.ProducerPersistenceMapperImpl;
import com.safralogic.backend.modules.reports.api.dto.ReportResponseDTO;
import com.safralogic.backend.modules.reports.domain.enums.ReportStatus;
import com.safralogic.backend.modules.reports.infrastructure.repository.mapper.ReportPersistenceMapperImpl;
import com.safralogic.backend.modules.soilanalysis.api.mapper.SoilAnalysisApiMapperImpl;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.mapper.SoilAnalysisLayerPersistenceMapperImpl;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.mapper.SoilAnalysisPersistenceMapperImpl;
import com.safralogic.backend.modules.sync.application.exception.SyncBusinessException;
import com.safralogic.backend.modules.sync.application.facade.SyncDeletionRecorder;
import com.safralogic.backend.modules.sync.application.service.SyncChangesService;
import com.safralogic.backend.modules.sync.application.service.SyncCursorCodec;
import com.safralogic.backend.modules.sync.domain.enums.SyncEntity;
import com.safralogic.backend.modules.sync.domain.model.SyncChanges;
import com.safralogic.backend.modules.sync.domain.model.SyncCursor;
import com.safralogic.backend.modules.sync.domain.model.SyncPosition;
import com.safralogic.backend.modules.visit.api.mapper.VisitApiMapperImpl;
import com.safralogic.backend.modules.visit.infrastructure.repository.mapper.VisitDiagnosticItemPersistenceMapperImpl;
import com.safralogic.backend.modules.visit.infrastructure.repository.mapper.VisitPersistenceMapperImpl;
import com.safralogic.backend.shared.util.BrazilDateTime;

/**
 * Feed de sincronização contra Postgres de verdade: a consulta é nativa (o @SQLRestriction não vale), então
 * o filtro por dono é refeito à mão e H2 não prova isso. Roda só quando SYNC_PG_URL aponta para um Postgres
 * descartável (docker run --name safralogic-sync-teste ...; SYNC_PG_USER, SYNC_PG_PASSWORD); sem a variável, é
 * pulado. O banco é recriado a cada execução (create-drop): não aponte para dado que importe.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@EnabledIfEnvironmentVariable(named = "SYNC_PG_URL", matches = "jdbc:postgresql://.+")
@ImportAutoConfiguration(JacksonAutoConfiguration.class)
@Import({ FarmFieldCountEnricher.class, ProducerFarmCountEnricher.class, FieldCountsByFarmAdapter.class,
        FarmCountsByProducerAdapter.class, VisitLibraryNameEnricher.class, AgriLibraryLookupAdapter.class, SyncScan.class, AgriculturalLibrarySyncConfig.class, ProducerSyncConfig.class, FarmSyncConfig.class, FieldSyncConfig.class,
        CycleSyncConfig.class, OperationSyncConfig.class, VisitSyncConfig.class, SoilAnalysisSyncConfig.class,
        SoilCalculationSyncConfig.class, ReportSyncConfig.class, AgriculturalLibraryPersistenceMapperImpl.class,
        AgriculturalLibraryMapperImpl.class, ProducerPersistenceMapperImpl.class, ProducerApiMapperImpl.class,
        FarmPersistenceMapperImpl.class, FarmApiMapperImpl.class, FieldPersistenceMapperImpl.class,
        FieldApiMapperImpl.class, CyclePersistenceMapperImpl.class, CycleApiMapperImpl.class,
        OperationPersistenceMapperImpl.class, OperationApiMapperImpl.class, VisitPersistenceMapperImpl.class,
        VisitDiagnosticItemPersistenceMapperImpl.class, VisitApiMapperImpl.class,
        SoilAnalysisPersistenceMapperImpl.class, SoilAnalysisLayerPersistenceMapperImpl.class,
        SoilAnalysisApiMapperImpl.class, SoilCalculationPersistenceMapperImpl.class,
        ReportPersistenceMapperImpl.class })
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class SyncFeedPostgresTest {

    @DynamicPropertySource
    static void postgres(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> System.getenv("SYNC_PG_URL"));
        registry.add("spring.datasource.username", () -> System.getenv("SYNC_PG_USER"));
        registry.add("spring.datasource.password", () -> System.getenv("SYNC_PG_PASSWORD"));
        registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
        // As tabelas moram no schema do módulo; o SQL das fixtures usa o nome simples, então o caminho de busca lista todos.
        registry.add("spring.datasource.hikari.connection-init-sql", () -> "SET search_path TO account, agrilibrary,"
                + " agrocalculator, alert, cycle, farm, field, inventory, operation, producer, reports, soilanalysis,"
                + " sync, visit, zarc, public");
        registry.add("spring.jpa.database-platform", () -> "com.safralogic.backend.shared.infrastructure.persistence.ConvertedEnumWithoutCheckPostgreSQLDialect");
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "create-drop");
    }

    private static final String ANA = "ana-sub";
    private static final String BRUNO = "bruno-sub";
    // Cobre as 11 entidades: uma lápide por entidade e por dono, com ids que não existem em tabela nenhuma.
    private static final long TOMBSTONE_ANA = 900_001L;
    private static final long TOMBSTONE_BRUNO = 900_002L;

    @Autowired private JdbcTemplate jdbc;
    @Autowired private SyncChangesService service;
    @Autowired private SyncCursorCodec codec;
    @Autowired private SyncDeletionRecorder recorder;
    @Autowired private PlatformTransactionManager transactionManager;
    @Autowired private Clock clock;

    private int counter;

    /** O que cada conta enxerga, por entidade: ids vivos e ids excluídos. */
    private record Expected(Map<SyncEntity, Set<Long>> live, Map<SyncEntity, Set<Long>> deleted) {
    }

    @BeforeEach
    void cleanAll() {
        jdbc.execute("TRUNCATE sync_tombstones, soil_analysis_layers, soil_calculations, reports, soil_analyses,"
                + " visit_diagnostic_item, visits, operations, cycles, fields, farms, producers, agricultural_library"
                + " RESTART IDENTITY CASCADE");
    }

    // ===== fixtures por SQL: controlam active, datas e dono sem passar pelas regras da aplicação =====

    private long insert(String sql, Object... args) {
        return jdbc.queryForObject(sql + " RETURNING id", Long.class, args);
    }

    private long producer(String owner, boolean active, LocalDateTime created, LocalDateTime updated) {
        int n = ++counter;
        return insert("INSERT INTO producers (name, email, document, document_type, user_id, active, created_at, updated_at)"
                + " VALUES (?, ?, ?, 'CPF', ?, ?, ?, ?)", "Produtor " + n, "p" + n + "@teste.com", "doc-" + n, owner, active,
                created, updated);
    }

    private long farm(String owner, long producerId, boolean active) {
        return insert("INSERT INTO farms (name, city, state, producer_id, user_id, active, created_at) VALUES"
                + " ('Fazenda', 'Cidade', 'SP', ?, ?, ?, ?)", producerId, owner, active, LocalDateTime.now(BrazilDateTime.ZONE));
    }

    private long field(long farmId, boolean active) {
        return insert("INSERT INTO fields (farm_id, identification, area, active, created_at) VALUES (?, 'T1', 10, ?, ?)",
                farmId, active, LocalDateTime.now(BrazilDateTime.ZONE));
    }

    private long library(String owner, boolean active) {
        int n = ++counter;
        return insert("INSERT INTO agricultural_library (name, type, user_id, active, created_at) VALUES (?, 'PEST', ?, ?, ?)",
                "Item " + n, owner, active, LocalDateTime.now(BrazilDateTime.ZONE));
    }

    private long cycle(long fieldId) {
        return insert("INSERT INTO cycles (field_id, name, culture, start_date, status, created_at)"
                + " VALUES (?, 'Safra', 'Soja', CURRENT_DATE, 'ACTIVE', ?)", fieldId, LocalDateTime.now(BrazilDateTime.ZONE));
    }

    private long operation(long fieldId, String createdBy, boolean active, LocalDateTime created, LocalDateTime updated) {
        return insert("INSERT INTO operations (field_id, type, status, date, time, area, created_by, active, created_at, updated_at)"
                + " VALUES (?, 'PLANTING', 'PENDING', CURRENT_DATE, CURRENT_TIME, 1, ?, ?, ?, ?)", fieldId, createdBy, active,
                created, updated);
    }

    private long visit(long fieldId, long cycleId, String user, boolean active) {
        return insert("INSERT INTO visits (field_id, cycle_id, title, date, hora_inicio, usuario_id, status, active, created_at)"
                + " VALUES (?, ?, 'Visita', CURRENT_DATE, CURRENT_TIME, ?, 'OPEN', ?, ?)", fieldId, cycleId, user, active,
                LocalDateTime.now(BrazilDateTime.ZONE));
    }

    private long analysis(long fieldId) {
        int n = ++counter;
        return insert("INSERT INTO soil_analyses (field_id, file_name, object_key, created_at) VALUES (?, 'laudo.pdf', ?, ?)",
                fieldId, "laudo-" + n, LocalDateTime.now(BrazilDateTime.ZONE));
    }

    private long layer(long analysisId, Long fieldId, int row) {
        return insert("INSERT INTO soil_analysis_layers (soil_analysis_id, row_index, field_id, created_at) VALUES (?, ?, ?, ?)",
                analysisId, row, fieldId, LocalDateTime.now(BrazilDateTime.ZONE));
    }

    private long calculation(long fieldId, String user) {
        return insert("INSERT INTO soil_calculations (field_id, method, method_name, formula, source, input, result, created_by, created_at)"
                + " VALUES (?, 'SOIL_FERTILITY_INDICES', 'm', 'f', 's', CAST('{}' AS json), CAST('{}' AS json), ?, ?)", fieldId,
                user, LocalDateTime.now(BrazilDateTime.ZONE));
    }

    private long report(long farmId, long fieldId, String generatedBy) {
        int n = ++counter;
        return insert("INSERT INTO reports (farm_id, field_id, type, use_ai, file_name, object_key, generated_by, created_at)"
                + " VALUES (?, ?, 'VISIT', false, 'r.pdf', ?, ?, ?)", farmId, fieldId, "rel-" + n, generatedBy,
                LocalDateTime.now(BrazilDateTime.ZONE));
    }

    private void tombstone(SyncEntity entity, long id, String owner) {
        jdbc.update("INSERT INTO sync_tombstones (entity, entity_id, owner_id, deleted_at) VALUES (?, ?, ?, ?)",
                entity.getPath(), id, owner, LocalDateTime.now(BrazilDateTime.ZONE));
    }

    /** Dados completos de um dono, com linhas vivas, excluídas logicamente e lápides nas 11 entidades. */
    private Expected seed(String owner, long tombstoneId, String otherOwnerForTraps) {
        LocalDateTime now = LocalDateTime.now(BrazilDateTime.ZONE);
        Map<SyncEntity, Set<Long>> live = new EnumMap<>(SyncEntity.class);
        Map<SyncEntity, Set<Long>> deleted = new EnumMap<>(SyncEntity.class);
        for (SyncEntity e : SyncEntity.values()) {
            live.put(e, new HashSet<>());
            deleted.put(e, new HashSet<>());
        }
        long libLive = library(owner, true);
        long libDead = library(owner, false);
        live.get(SyncEntity.LIBRARY).add(libLive);
        deleted.get(SyncEntity.LIBRARY).add(libDead);

        long prodLive = producer(owner, true, now, null);
        long prodDead = producer(owner, false, now, now);
        live.get(SyncEntity.PRODUCER).add(prodLive);
        deleted.get(SyncEntity.PRODUCER).add(prodDead);

        long farmLive = farm(owner, prodLive, true);
        long farmDead = farm(owner, prodLive, false);
        live.get(SyncEntity.FARM).add(farmLive);
        deleted.get(SyncEntity.FARM).add(farmDead);

        long fieldLive = field(farmLive, true);
        long fieldDead = field(farmLive, false);
        live.get(SyncEntity.FIELD).add(fieldLive);
        deleted.get(SyncEntity.FIELD).add(fieldDead);

        long cycleId = cycle(fieldLive);
        live.get(SyncEntity.CYCLE).add(cycleId);

        // created_by nulo (5 de 6 na base real): a posse vem do talhão, nunca de created_by
        live.get(SyncEntity.OPERATION).add(operation(fieldLive, null, true, now, null));
        live.get(SyncEntity.OPERATION).add(operation(fieldLive, owner, true, now, null));
        deleted.get(SyncEntity.OPERATION).add(operation(fieldLive, null, false, now, now));
        if (otherOwnerForTraps != null) {
            // operação do talhão deste dono criada pelo OUTRO usuário: continua sendo deste dono
            live.get(SyncEntity.OPERATION).add(operation(fieldLive, otherOwnerForTraps, true, now, null));
        }

        live.get(SyncEntity.VISIT).add(visit(fieldLive, cycleId, owner, true));
        deleted.get(SyncEntity.VISIT).add(visit(fieldLive, cycleId, owner, false));

        long analysisId = analysis(fieldLive);
        live.get(SyncEntity.SOIL_ANALYSIS).add(analysisId);
        live.get(SyncEntity.SOIL_ANALYSIS_LAYER).add(layer(analysisId, null, 0));
        live.get(SyncEntity.SOIL_ANALYSIS_LAYER).add(layer(analysisId, fieldLive, 1));
        live.get(SyncEntity.SOIL_CALCULATION).add(calculation(fieldLive, owner));
        live.get(SyncEntity.REPORT).add(report(farmLive, fieldLive, owner));

        for (SyncEntity e : SyncEntity.values()) {
            tombstone(e, tombstoneId, owner);
            deleted.get(e).add(tombstoneId);
        }
        return new Expected(live, deleted);
    }

    private Set<Long> idsOf(List<Object> items) {
        return items.stream().map(i -> {
            try {
                return (Long) i.getClass().getMethod("id").invoke(i);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }).collect(Collectors.toSet());
    }

    private String plan(String sql) {
        return String.join("\n", jdbc.queryForList("EXPLAIN (ANALYZE, COSTS OFF) " + sql, String.class));
    }

    private List<SyncChanges> drain(SyncEntity entity, String owner, int limit) {
        List<SyncChanges> pages = new ArrayList<>();
        String cursor = null;
        do {
            SyncChanges page = service.changes(entity, owner, cursor, limit);
            pages.add(page);
            cursor = page.nextCursor();
            if (!page.hasMore()) {
                break;
            }
        } while (pages.size() < 100);
        return pages;
    }

    // ===== acesso cruzado: cada entidade, cada conta, incluindo excluídos e deletedIds =====

    @Test
    void eachAccountSeesOnlyItsOwnRows_forEveryEntity_includingDeletedIds() {
        Expected ana = seed(ANA, TOMBSTONE_ANA, BRUNO);
        Expected bruno = seed(BRUNO, TOMBSTONE_BRUNO, ANA);
        // armadilhas que ninguém pode ver: camada de laudo da Ana apontando para talhão do Bruno,
        // e camada órfã (laudo que não existe mais)
        long brunoField = jdbc.queryForObject("SELECT min(id) FROM fields WHERE farm_id IN (SELECT id FROM farms WHERE user_id = ?)",
                Long.class, BRUNO);
        long anaAnalysis = jdbc.queryForObject("SELECT min(a.id) FROM soil_analyses a JOIN fields f ON f.id = a.field_id"
                + " JOIN farms o ON o.id = f.farm_id WHERE o.user_id = ?", Long.class, ANA);
        long crossLayer = layer(anaAnalysis, brunoField, 99);
        long orphanLayer = layer(987_654L, null, 0);

        for (SyncEntity entity : SyncEntity.values()) {
            for (Object[] who : new Object[][] { { ANA, ana, BRUNO, bruno }, { BRUNO, bruno, ANA, ana } }) {
                String owner = (String) who[0];
                Expected mine = (Expected) who[1];
                Expected theirs = (Expected) who[3];
                List<SyncChanges> pages = drain(entity, owner, 3);
                Set<Long> items = new HashSet<>();
                Set<Long> deletedIds = new HashSet<>();
                pages.forEach(p -> {
                    items.addAll(idsOf(p.items()));
                    deletedIds.addAll(p.deletedIds());
                });
                assertThat(items).as("%s vivos de %s", entity, owner).isEqualTo(mine.live().get(entity));
                assertThat(deletedIds).as("%s excluídos de %s", entity, owner).isEqualTo(mine.deleted().get(entity));
                // nada do outro: nem vivo, nem excluído, nem lápide
                assertThat(items).as("%s: vivos do outro em %s", entity, owner).doesNotContainAnyElementsOf(theirs.live().get(entity));
                assertThat(deletedIds).as("%s: excluídos do outro em %s", entity, owner)
                        .doesNotContainAnyElementsOf(theirs.deleted().get(entity));
                if (entity == SyncEntity.SOIL_ANALYSIS_LAYER) {
                    assertThat(items).as("camada cruzada/órfã em %s", owner).doesNotContain(crossLayer, orphanLayer);
                    assertThat(deletedIds).doesNotContain(crossLayer, orphanLayer);
                }
            }
        }
    }

    @Test
    void anAccountWithNoDataGetsNothing() {
        seed(ANA, TOMBSTONE_ANA, null);
        for (SyncEntity entity : SyncEntity.values()) {
            SyncChanges page = service.changes(entity, "ninguem", null, null);
            assertThat(page.items()).as(entity.name()).isEmpty();
            assertThat(page.deletedIds()).as(entity.name()).isEmpty();
            assertThat(page.hasMore()).isFalse();
        }
    }

    // ===== paginação, janela, 410, cursor hostil, limite =====

    @Test
    void pagesWalkTheWholeSetInOrderWithoutRepeatingOrSkipping() {
        long producer = producer(ANA, true, LocalDateTime.now(BrazilDateTime.ZONE), null);
        long farm = farm(ANA, producer, true);
        long field = field(farm, true);
        LocalDateTime base = LocalDateTime.now(BrazilDateTime.ZONE).minusDays(2);
        List<Long> expected = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            // dois com a mesma data: o id desempata
            expected.add(operation(field, null, true, base.plusMinutes(i / 2), null));
        }

        List<SyncChanges> pages = drain(SyncEntity.OPERATION, ANA, 3);

        assertThat(pages).hasSize(3);
        assertThat(pages.get(0).hasMore()).isTrue();
        assertThat(pages.get(2).hasMore()).isFalse();
        List<Long> seen = pages.stream().flatMap(p -> p.items().stream()).map(i -> idsOf(List.of(i)).iterator().next()).toList();
        assertThat(seen).containsExactlyElementsOf(expected);
    }

    @Test
    void aRowCommittedLateInsideTheFiveMinuteWindowIsStillDelivered() {
        long producer = producer(ANA, true, LocalDateTime.now(BrazilDateTime.ZONE), null);
        long farm = farm(ANA, producer, true);
        long field = field(farm, true);
        LocalDateTime now = LocalDateTime.now(BrazilDateTime.ZONE);
        long first = operation(field, null, true, now.minusSeconds(30), null);

        SyncChanges one = service.changes(SyncEntity.OPERATION, ANA, null, null);
        assertThat(idsOf(one.items())).containsExactly(first);

        // transação lenta: a linha recebe data de 3 minutos atrás mas só aparece agora
        long late = operation(field, null, true, now.minusMinutes(3), null);
        SyncChanges two = service.changes(SyncEntity.OPERATION, ANA, one.nextCursor(), null);

        assertThat(idsOf(two.items())).contains(late);
    }

    @Test
    void aCursorIssuedMoreThan180DaysAgoIsGone() {
        String old = codec.encode(SyncEntity.OPERATION, new SyncCursor(
                new SyncPosition(LocalDateTime.now(clock).minusDays(10), 0), LocalDateTime.now(clock).minusDays(181)));

        assertThatThrownBy(() -> service.changes(SyncEntity.OPERATION, ANA, old, null))
                .isInstanceOfSatisfying(SyncBusinessException.class,
                        e -> assertThat(e.getHttpStatus()).isEqualTo(HttpStatus.GONE));
    }

    @Test
    void anOldRowDateButAFreshCursorIsNotGone() {
        String cursor = codec.encode(SyncEntity.OPERATION, new SyncCursor(
                new SyncPosition(LocalDateTime.now(clock).minusDays(400), 0), LocalDateTime.now(clock).minusDays(1)));

        assertThat(service.changes(SyncEntity.OPERATION, ANA, cursor, null).items()).isEmpty();
    }

    @Test
    void malformedAndForeignCursorsAreBadRequestWithoutDetail() {
        String otherEntity = codec.encode(SyncEntity.FARM, new SyncCursor(new SyncPosition(LocalDateTime.now(clock), 1),
                LocalDateTime.now(clock)));
        for (String bad : new String[] { "lixo", "%%%", otherEntity, "A".repeat(500), "djF8b3BlcmF0aW9uc3x4fDF8Mg" }) {
            assertThatThrownBy(() -> service.changes(SyncEntity.OPERATION, ANA, bad, null))
                    .as(bad.length() > 20 ? bad.substring(0, 20) : bad)
                    .isInstanceOfSatisfying(SyncBusinessException.class,
                            e -> assertThat(e.getHttpStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
        }
    }

    @Test
    void limitIsCappedAndZeroIsRejected() {
        assertThat(service.changes(SyncEntity.OPERATION, ANA, null, 1_000_000).hasMore()).isFalse();
        assertThatThrownBy(() -> service.changes(SyncEntity.OPERATION, ANA, null, 0))
                .isInstanceOfSatisfying(SyncBusinessException.class,
                        e -> assertThat(e.getHttpStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
    }

    // ===== lápide de exclusão definitiva: dono resolvido pela linha, só do dono, e a camada some junto =====

    @Test
    void recordingADeletionAfterTheRowIsGoneReachesOnlyTheOwner() {
        Expected ana = seed(ANA, TOMBSTONE_ANA, null);
        seed(BRUNO, TOMBSTONE_BRUNO, null);
        long calc = ana.live().get(SyncEntity.SOIL_CALCULATION).iterator().next();
        long layerId = ana.live().get(SyncEntity.SOIL_ANALYSIS_LAYER).iterator().next();

        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            recorder.recordDeleted(SyncEntity.SOIL_CALCULATION, List.of(calc));
            recorder.recordDeleted(SyncEntity.SOIL_ANALYSIS_LAYER, List.of(layerId));
            jdbc.update("DELETE FROM soil_calculations WHERE id = ?", calc);
            jdbc.update("DELETE FROM soil_analysis_layers WHERE id = ?", layerId);
        });

        Set<Long> anaCalc = drain(SyncEntity.SOIL_CALCULATION, ANA, 50).stream().flatMap(p -> p.deletedIds().stream())
                .collect(Collectors.toSet());
        Set<Long> brunoCalc = drain(SyncEntity.SOIL_CALCULATION, BRUNO, 50).stream().flatMap(p -> p.deletedIds().stream())
                .collect(Collectors.toSet());
        Set<Long> anaLayers = drain(SyncEntity.SOIL_ANALYSIS_LAYER, ANA, 50).stream().flatMap(p -> p.deletedIds().stream())
                .collect(Collectors.toSet());
        assertThat(anaCalc).contains(calc);
        assertThat(brunoCalc).doesNotContain(calc);
        assertThat(anaLayers).contains(layerId);
    }

    @Test
    void recordingOutsideATransactionIsRefused() {
        assertThatThrownBy(() -> recorder.recordDeleted(SyncEntity.SOIL_CALCULATION, List.of(1L)))
                .isInstanceOf(IllegalTransactionStateException.class);
    }

    @Test
    void theItemsAreTheSameShapeAsTheCurrentApiResponses() {
        seed(ANA, TOMBSTONE_ANA, null);
        Map<SyncEntity, String> expectedType = new EnumMap<>(SyncEntity.class);
        for (SyncEntity entity : SyncEntity.values()) {
            SyncChanges page = service.changes(entity, ANA, null, null);
            assertThat(page.items()).as(entity.name()).isNotEmpty();
            expectedType.put(entity, page.items().get(0).getClass().getSimpleName());
        }
        assertThat(expectedType).containsEntry(SyncEntity.OPERATION, "OperationResponse")
                .containsEntry(SyncEntity.SOIL_ANALYSIS_LAYER, "SoilAnalysisLayerResponse")
                .containsEntry(SyncEntity.PRODUCER, "ProducerResponse")
                .containsEntry(SyncEntity.VISIT, "VisitResponse");
    }

    @Test
    void aReportThatFinishesAfterTheCursor_comesDownAgain_withItsNewStatus() {
        long producer = producer(ANA, true, LocalDateTime.now(BrazilDateTime.ZONE), null);
        long farm = farm(ANA, producer, true);
        long field = field(farm, true);
        // Pedido de dois dias atrás, ainda gerando: fora da janela de 5 minutos do cursor.
        long id = insert("INSERT INTO reports (farm_id, field_id, type, use_ai, file_name, object_key, generated_by,"
                + " created_at, status) VALUES (?, ?, 'VISIT', false, 'r.pdf', 'rel-status', ?, ?, 'GENERATING')",
                farm, field, ANA, LocalDateTime.now(BrazilDateTime.ZONE).minusDays(2));
        SyncChanges first = service.changes(SyncEntity.REPORT, ANA, null, null);
        assertThat(idsOf(first.items())).containsExactly(id);

        jdbc.update("UPDATE reports SET status = 'READY', updated_at = ? WHERE id = ?",
                LocalDateTime.now(BrazilDateTime.ZONE), id);
        SyncChanges second = service.changes(SyncEntity.REPORT, ANA, first.nextCursor(), null);

        assertThat(idsOf(second.items())).containsExactly(id);
        assertThat(((ReportResponseDTO) second.items().get(0)).status()).isEqualTo(ReportStatus.READY);
    }

    @Test
    void theReportCursorQueryUsesTheV2IndexFromTheReportStatusScript() throws Exception {
        runSqlFile("docs/sql/2026-11-report-status.sql");
        jdbc.execute("INSERT INTO reports (farm_id, field_id, type, use_ai, file_name, object_key, generated_by, created_at, status)"
                + " SELECT 1, 1, 'VISIT', false, 'r.pdf', 'k'||g, 'u'||(g % 40), TIMESTAMP '2026-01-01' + g * INTERVAL '1 minute',"
                + " 'READY' FROM generate_series(1, 60000) g");
        jdbc.execute("ANALYZE");

        String feed = NativeSyncChangeFeedAdapter.sqlFor(SyncEntity.REPORT)
                .replace(":entity", "'reports'").replace(":owner", "'u7'")
                .replace(":afterTs", "TIMESTAMP '2026-02-10 00:00:00'").replace(":afterId", "0") + " LIMIT 201";
        String plan = plan(feed);
        System.out.println("PLANO DO FEED (reports):\n" + plan);

        assertThat(plan).contains("idx_sync_feed_reports_v2");
        assertThat(plan).containsPattern("Index Cond: .*generated_by.*ROW\\(COALESCE\\(updated_at, created_at");
    }

    private void runSqlFile(String path) throws Exception {
        String script = Files.readString(Path.of(path)).lines()
                .filter(l -> !l.strip().startsWith("--")).collect(Collectors.joining("\n"));
        for (String statement : script.split(";")) {
            if (!statement.isBlank()) {
                jdbc.execute(statement.strip());
            }
        }
    }

    // ===== índice: a consulta do cursor repete a expressão do índice e o Postgres o usa =====

    @Test
    void theCursorQueryUsesTheExpressionIndexFromTheSqlFile() throws Exception {
        runSqlFile("docs/sql/2026-11-sync-feed-indexes.sql");
        // 40 donos, 1 fazenda e 5 talhões cada; 60 mil operações em ordem de data. Comprimido em SQL de massa.
        jdbc.execute("INSERT INTO producers (name, email, document, document_type, user_id, active, created_at)"
                + " SELECT 'p', 'p'||g||'@x.com', 'd'||g, 'CPF', 'u'||g, true, now() FROM generate_series(1, 40) g");
        jdbc.execute("INSERT INTO farms (name, city, state, producer_id, user_id, active, created_at)"
                + " SELECT 'f', 'c', 'SP', p.id, p.user_id, true, now() FROM producers p");
        jdbc.execute("INSERT INTO fields (farm_id, identification, area, active, created_at)"
                + " SELECT f.id, 't'||g, 10, true, now() FROM farms f, generate_series(1, 5) g");
        jdbc.execute("INSERT INTO operations (field_id, type, status, date, time, area, active, created_at)"
                + " SELECT (SELECT min(id) FROM fields) + (g % 200), 'PLANTING', 'PENDING', CURRENT_DATE, CURRENT_TIME, 1, true,"
                + " TIMESTAMP '2026-01-01' + g * INTERVAL '1 minute' FROM generate_series(1, 60000) g");
        jdbc.execute("ANALYZE");

        // A consulta real do feed (dono por junção), para um dono com metade da tabela e cursor recente.
        String feed = NativeSyncChangeFeedAdapter.sqlFor(SyncEntity.OPERATION)
                .replace(":entity", "'operations'").replace(":owner", "'u7'")
                .replace(":afterTs", "TIMESTAMP '2026-02-10 00:00:00'").replace(":afterId", "0") + " LIMIT 201";
        jdbc.execute("UPDATE operations SET field_id = (SELECT min(f.id) FROM fields f JOIN farms o ON o.id = f.farm_id"
                + " WHERE o.user_id = 'u7') WHERE id % 2 = 0");
        jdbc.execute("ANALYZE");
        String plan = plan(feed);
        System.out.println("PLANO DO FEED (operations, dono grande):\n" + plan);

        // o Index Cond tem de cobrir o dono E a comparação de linha com a expressão: sem filtro depois
        assertThat(plan).contains("Index Scan using idx_sync_feed_operations");
        assertThat(plan).containsPattern("Index Cond: \\(\\(field_id = p\\.id\\) AND \\(ROW\\(COALESCE\\(updated_at, created_at");
        assertThat(plan).doesNotContain("Rows Removed by Filter: 5");
    }
}
