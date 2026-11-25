package com.safralogic.backend.shared.infrastructure.persistence;

import com.safralogic.backend.shared.testsupport.ModuleSchemas;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.safralogic.backend.modules.agrilibrary.domain.enums.AgriculturalLibraryType;
import com.safralogic.backend.modules.agrilibrary.domain.port.FindAgriLibraryPort;
import com.safralogic.backend.modules.agrilibrary.infrastructure.repository.entity.AgriculturalLibraryJpaEntity;
import com.safralogic.backend.modules.cycle.application.service.CycleAccessGuard;
import com.safralogic.backend.modules.farm.application.exception.FarmNotFoundException;
import com.safralogic.backend.modules.farm.application.service.CreateFarmService;
import com.safralogic.backend.modules.farm.domain.dto.request.CreateFarmDomainRequest;
import com.safralogic.backend.modules.farm.domain.port.FarmFindPort;
import com.safralogic.backend.modules.farm.domain.port.FarmSavePort;
import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.application.facade.OwnedFieldFinder;
import com.safralogic.backend.modules.field.application.service.CreateFieldService;
import com.safralogic.backend.modules.field.application.service.FindFieldService;
import com.safralogic.backend.modules.field.domain.dto.request.CreateFieldDomainRequest;
import com.safralogic.backend.modules.field.domain.port.FieldByCreatorRequestReader;
import com.safralogic.backend.modules.field.domain.port.FieldByIdReader;
import com.safralogic.backend.modules.field.domain.port.FieldSavePort;
import com.safralogic.backend.modules.field.infrastructure.repository.entity.FieldJpaEntity;
import com.safralogic.backend.modules.operation.application.service.OperationAccessGuard;
import com.safralogic.backend.modules.producer.application.exception.ProducerNotFoundException;
import com.safralogic.backend.modules.producer.domain.port.ProducerFindPort;
import com.safralogic.backend.modules.visit.application.exception.VisitBusinessException;
import com.safralogic.backend.modules.visit.application.service.VisitDiagnosticItemsResolver;
import com.safralogic.backend.modules.visit.domain.dto.DiagnosticItemDomainRequest;
import com.safralogic.backend.modules.visit.domain.entity.VisitDiagnosticItem;
import com.safralogic.backend.modules.visit.domain.enums.SeverityLevel;
import com.safralogic.backend.shared.CrossModulePortsTestConfig;
import com.safralogic.backend.shared.sync.SyncTestSupport;
import com.safralogic.backend.shared.sync.SyncTestSupport.Hierarchy;

/**
 * Sem chave estrangeira entre módulos (Fase 2 do Flyway), quem barra a referência errada é a aplicação. Aqui a
 * prova é contra o PostgreSQL de verdade, onde o banco aceitaria a linha órfã: o serviço real, com as portas
 * reais por baixo, recusa produtor, fazenda, talhão ou item da biblioteca que não existe ou é de outra conta, e
 * nada é gravado. É o que as chaves faziam e que o teste de serviço com Mockito não prova, porque lá a porta é
 * de mentira.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers(disabledWithoutDocker = true)
@Import(CrossModulePortsTestConfig.class)
class CrossModuleIntegrityWithoutForeignKeysTest {

    private static final long MISSING_ID = 987_654_321L;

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
    @Autowired private ProducerFindPort producers;
    @Autowired private FarmFindPort farms;
    @Autowired private FieldByIdReader fields;
    @Autowired private FindAgriLibraryPort libraries;

    private final FarmSavePort farmSave = mock(FarmSavePort.class);
    private final FieldSavePort fieldSave = mock(FieldSavePort.class);

    @Test
    void theDatabaseHasNoForeignKeyBetweenModules_soTheApplicationIsTheOnlyGuard() {
        // O que as chaves cortadas na V3 ligavam; a do item diagnóstico com a visita (mesmo módulo) não entra.
        List<String> foreignKeys = jdbc.queryForList("""
                SELECT tc.table_name || '.' || kcu.column_name
                FROM information_schema.table_constraints tc
                JOIN information_schema.key_column_usage kcu
                  ON kcu.constraint_name = tc.constraint_name AND kcu.table_schema = tc.table_schema
                WHERE tc.constraint_type = 'FOREIGN KEY' AND tc.table_schema = 'public'
                  AND (tc.table_name, kcu.column_name) IN (('farms', 'producer_id'), ('fields', 'farm_id'),
                       ('operations', 'field_id'), ('cycles', 'field_id'), ('visit_diagnostic_item', 'agrilibrary_id'))
                """, String.class);
        assertThat(foreignKeys).isEmpty();

        // E o banco de fato aceita a linha órfã: sem a conferência da aplicação, nada a impediria.
        FieldJpaEntity orphan = em.persistAndFlush(FieldJpaEntity.builder().farmId(MISSING_ID).identification("Órfão")
                .area(BigDecimal.TEN).soilType("S").active(true).build());
        assertThat(orphan.getId()).isNotNull();
    }

    @Test
    void createFarm_producerThatDoesNotExist_isRefusedAndNothingIsSaved() {
        CreateFarmService service = new CreateFarmService(farmSave, producers, farms);

        assertThatThrownBy(() -> service.execute(new CreateFarmDomainRequest("Fazenda", "Cidade", "ST", MISSING_ID, "ana")))
                .isInstanceOf(ProducerNotFoundException.class);
        verifyNoInteractions(farmSave);
    }

    @Test
    void createFarm_producerOfAnotherUser_isRefusedAndNothingIsSaved() {
        Hierarchy bruno = SyncTestSupport.persistHierarchy(em, transactionManager, "bruno");
        CreateFarmService service = new CreateFarmService(farmSave, producers, farms);

        assertThatThrownBy(() -> service.execute(new CreateFarmDomainRequest("Fazenda", "Cidade", "ST", bruno.producerId(), "ana")))
                .isInstanceOf(ProducerNotFoundException.class);
        verifyNoInteractions(farmSave);
    }

    @Test
    void createField_farmThatDoesNotExist_isRefusedAndNothingIsSaved() {
        CreateFieldService service = new CreateFieldService(fieldSave, farms, mock(FieldByCreatorRequestReader.class));

        assertThatThrownBy(() -> service.execute(fieldRequest(MISSING_ID, "ana")))
                .isInstanceOf(FarmNotFoundException.class);
        verifyNoInteractions(fieldSave);
    }

    @Test
    void createField_farmOfAnotherUser_isRefusedAndNothingIsSaved() {
        Hierarchy bruno = SyncTestSupport.persistHierarchy(em, transactionManager, "bruno");
        CreateFieldService service = new CreateFieldService(fieldSave, farms, mock(FieldByCreatorRequestReader.class));

        assertThatThrownBy(() -> service.execute(fieldRequest(bruno.farmId(), "ana")))
                .isInstanceOf(FarmNotFoundException.class);
        verifyNoInteractions(fieldSave);
    }

    @Test
    void cycleAndOperationOnAFieldOfAnotherUser_areRefusedWithTheSameAnswerAsAMissingField() {
        Hierarchy bruno = SyncTestSupport.persistHierarchy(em, transactionManager, "bruno");
        OwnedFieldFinder finder = new FindFieldService(fields, farms)::execute;
        CycleAccessGuard cycleGuard = new CycleAccessGuard(null, finder);
        OperationAccessGuard operationGuard = new OperationAccessGuard(finder, null);

        assertThatThrownBy(() -> cycleGuard.requireOwnedField(bruno.fieldId(), "ana"))
                .isInstanceOf(FieldNotFoundException.class);
        assertThatThrownBy(() -> operationGuard.requireOwnedField(bruno.fieldId(), "ana"))
                .isInstanceOf(FieldNotFoundException.class);
        assertThatThrownBy(() -> operationGuard.requireOwnedField(MISSING_ID, "ana"))
                .isInstanceOf(FieldNotFoundException.class);

        // O dono continua passando: a recusa acima é pelo dono, não porque a conferência recusa tudo.
        operationGuard.requireOwnedField(bruno.fieldId(), "bruno");
        cycleGuard.requireOwnedField(bruno.fieldId(), "bruno");
    }

    @Test
    void diagnosticItem_libraryItemThatDoesNotExistOrBelongsToAnotherUser_isRefusedWhenStrict() {
        Long brunoItem = em.persistAndFlush(library("bruno", "Lagarta")).getId();
        Long anaItem = em.persistAndFlush(library("ana", "Ferrugem")).getId();
        VisitDiagnosticItemsResolver resolver = new VisitDiagnosticItemsResolver(libraries);

        assertThatThrownBy(() -> resolver.resolve(List.of(item(MISSING_ID)), "ana", true))
                .isInstanceOf(VisitBusinessException.class);
        assertThatThrownBy(() -> resolver.resolve(List.of(item(brunoItem)), "ana", true))
                .isInstanceOf(VisitBusinessException.class);

        // Fora do modo estrito o item recusado é descartado em silêncio (comportamento do web), nunca gravado.
        assertThat(resolver.resolve(List.of(item(MISSING_ID), item(brunoItem)), "ana", false)).isEmpty();

        // O item da própria conta resolve, com nome e tipo vindos da biblioteca.
        assertThat(resolver.resolve(List.of(item(anaItem)), "ana", true))
                .extracting(VisitDiagnosticItem::getAgriLibraryId, VisitDiagnosticItem::getAgriLibraryName)
                .containsExactly(tuple(anaItem, "Ferrugem"));
    }

    private static CreateFieldDomainRequest fieldRequest(Long farmId, String userId) {
        return new CreateFieldDomainRequest(farmId, "Talhão 1", BigDecimal.TEN, "Soja", "Argiloso", userId);
    }

    private static DiagnosticItemDomainRequest item(Long libraryItemId) {
        return new DiagnosticItemDomainRequest(null, SeverityLevel.LEVE, libraryItemId);
    }

    private static AgriculturalLibraryJpaEntity library(String userId, String name) {
        AgriculturalLibraryJpaEntity entity = new AgriculturalLibraryJpaEntity();
        entity.setName(name);
        entity.setType(AgriculturalLibraryType.PEST);
        entity.setUserId(userId);
        entity.setActive(true);
        return entity;
    }
}
