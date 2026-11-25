package com.safralogic.backend.modules.sync.infrastructure.feed;

import com.safralogic.backend.shared.testsupport.ModuleSchemas;
import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.safralogic.backend.modules.cycle.domain.enums.CycleStatus;
import com.safralogic.backend.modules.cycle.infrastructure.repository.entity.CycleJpaEntity;
import com.safralogic.backend.modules.field.domain.port.FieldOwnershipReader;
import com.safralogic.backend.modules.field.domain.port.OwnedFieldIdsReader;
import com.safralogic.backend.modules.field.infrastructure.repository.entity.FieldJpaEntity;
import com.safralogic.backend.modules.sync.domain.enums.SyncEntity;
import com.safralogic.backend.shared.CrossModulePortsTestConfig;
import com.safralogic.backend.shared.sync.SyncTestSupport;
import com.safralogic.backend.shared.sync.SyncTestSupport.Hierarchy;

/**
 * A regra "o dono do talhão é o dono da fazenda" tem duas escritas: em Java, no adaptador de talhões
 * ({@code FieldOwnershipAdapter}, pelas portas do módulo de fazendas), e em SQL, no feed de sincronização
 * ({@code SyncFeedSource}), que precisa da junção para paginar por data de alteração. Este teste roda as duas
 * contra o PostgreSQL de verdade, sobre os mesmos dados, e exige o mesmo resultado: se uma mudar sem a outra,
 * ele falha. Só entram estados consistentes (a exclusão da fazenda desce para os talhões dela); o feed também
 * entrega o que foi excluído, para o app apagar, e é por isso que a comparação é sobre as linhas vivas.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers(disabledWithoutDocker = true)
@Import(CrossModulePortsTestConfig.class)
class FieldOwnershipRuleMatchesFeedTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void postgres(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> ModuleSchemas.jdbcUrl(POSTGRES));
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "update");
        registry.add("spring.jpa.properties.hibernate.dialect",
                () -> "com.safralogic.backend.shared.infrastructure.persistence.ConvertedEnumWithoutCheckPostgreSQLDialect");
    }

    @Autowired private TestEntityManager em;
    @Autowired private PlatformTransactionManager transactionManager;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private OwnedFieldIdsReader ownedFieldIds;
    @Autowired private FieldOwnershipReader fieldOwnership;

    @Test
    void theJavaRuleAndTheFeedSqlAgreeOnWhoOwnsEachField() {
        String ana = "ana-" + System.nanoTime();
        String bruno = "bruno-" + System.nanoTime();

        Hierarchy anaActive = SyncTestSupport.persistHierarchy(em, transactionManager, ana);
        Long anaDeletedField = em.persistAndFlush(FieldJpaEntity.builder().farmId(anaActive.farmId())
                .identification("A2").area(BigDecimal.TEN).soilType("S").active(false).build()).getId();
        // Fazenda excluída: a exclusão desce para o talhão dela.
        Hierarchy anaDeletedFarm = SyncTestSupport.persistHierarchy(em, transactionManager, ana);
        jdbc.update("UPDATE fields SET active = false WHERE id = ?", anaDeletedFarm.fieldId());
        jdbc.update("UPDATE farms SET active = false WHERE id = ?", anaDeletedFarm.farmId());
        Hierarchy brunoActive = SyncTestSupport.persistHierarchy(em, transactionManager, bruno);

        // Cada leitura abaixo é uma requisição nova: sem o cache da sessão, que devolveria o talhão excluído.
        em.clear();

        Set<Long> allFields = Set.of(anaActive.fieldId(), anaDeletedField, anaDeletedFarm.fieldId(), brunoActive.fieldId());
        for (String owner : List.of(ana, bruno)) {
            Set<Long> byJava = new HashSet<>(ownedFieldIds.findOwnedFieldIds(owner));
            Set<Long> byFeed = new HashSet<>(liveFeedIds(SyncEntity.FIELD, owner));

            assertThat(byJava).as("talhões de %s: regra em Java", owner).isEqualTo(byFeed);
            for (Long fieldId : allFields) {
                assertThat(fieldOwnership.isFieldOwnedBy(fieldId, owner)).as("%s é de %s", fieldId, owner)
                        .isEqualTo(byFeed.contains(fieldId));
            }
        }
        assertThat(ownedFieldIds.findOwnedFieldIds(ana)).containsExactly(anaActive.fieldId());
        assertThat(ownedFieldIds.findOwnedFieldIds(bruno)).containsExactly(brunoActive.fieldId());
    }

    @Test
    void theRowsThatReachTheOwnerThroughTheirFieldFollowTheSameRule() {
        String ana = "ana-" + System.nanoTime();
        String bruno = "bruno-" + System.nanoTime();
        Hierarchy anaHierarchy = SyncTestSupport.persistHierarchy(em, transactionManager, ana);
        Hierarchy brunoHierarchy = SyncTestSupport.persistHierarchy(em, transactionManager, bruno);
        Long anaCycle = cycleOn(anaHierarchy.fieldId());
        Long brunoCycle = cycleOn(brunoHierarchy.fieldId());

        // A safra chega ao dono pela junção talhão-fazenda do feed; em Java, pelo talhão que o dono tem.
        assertThat(liveFeedIds(SyncEntity.CYCLE, ana)).containsExactly(anaCycle);
        assertThat(liveFeedIds(SyncEntity.CYCLE, bruno)).containsExactly(brunoCycle);
        assertThat(ownedFieldIds.findOwnedFieldIds(ana)).containsExactly(anaHierarchy.fieldId());
        assertThat(ownedFieldIds.findOwnedFieldIds(bruno)).containsExactly(brunoHierarchy.fieldId());
    }

    /** Os ids que o feed entregaria como vivos para o dono: a consulta é a do {@link SyncFeedSource}, sem a paginação. */
    private List<Long> liveFeedIds(SyncEntity entity, String owner) {
        SyncFeedSource source = SyncFeedSource.of(entity);
        String sql = "SELECT t.id FROM " + source.from() + " WHERE " + source.ownerColumn() + " = :owner" + source.extra()
                + " AND NOT (" + source.deleted() + ") ORDER BY t.id";
        return new NamedParameterJdbcTemplate(jdbc)
                .queryForList(sql, Map.of("owner", owner), Long.class);
    }

    private Long cycleOn(Long fieldId) {
        return em.persistAndFlush(CycleJpaEntity.builder().fieldId(fieldId).name("Safra").culture("Soja")
                .startDate(LocalDate.now()).status(CycleStatus.ACTIVE).build()).getId();
    }
}
