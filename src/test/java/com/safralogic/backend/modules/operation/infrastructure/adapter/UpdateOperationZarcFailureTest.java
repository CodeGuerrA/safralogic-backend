package com.safralogic.backend.modules.operation.infrastructure.adapter;

import com.safralogic.backend.shared.CrossModulePortsTestConfig;
import static org.assertj.core.api.Assertions.assertThat;
import com.safralogic.backend.shared.testsupport.ModuleSchemas;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.safralogic.backend.modules.cycle.application.facade.FieldActiveCycleReader;
import com.safralogic.backend.modules.cycle.application.facade.OwnedCycleReader;
import com.safralogic.backend.modules.field.application.facade.FieldReader;
import com.safralogic.backend.modules.field.domain.dto.FieldSummary;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.port.FieldFindPort;
import com.safralogic.backend.modules.operation.application.service.FindOperationService;
import com.safralogic.backend.modules.operation.application.service.OperationAccessGuard;
import com.safralogic.backend.modules.operation.application.service.PlantingProofRecorder;
import com.safralogic.backend.modules.operation.application.service.UpdateOperationService;
import com.safralogic.backend.modules.operation.domain.dto.request.UpdateOperationDomainRequest;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;
import com.safralogic.backend.modules.operation.infrastructure.repository.OperationRepository;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationAIMapperImpl;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationDetailsMapperImpl;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationPersistenceMapperImpl;
import com.safralogic.backend.modules.zarc.application.facade.ZarcPlantingFacade;
import com.safralogic.backend.modules.zarc.application.service.EvaluatePlantingService;
import com.safralogic.backend.modules.zarc.application.service.FieldZarcContextResolver;
import com.safralogic.backend.modules.zarc.application.service.GetFieldPlantingWindowService;
import com.safralogic.backend.modules.zarc.domain.port.ZarcCyclePlanReader;
import com.safralogic.backend.modules.zarc.infrastructure.persistence.ZarcFieldProfileJpaAdapter;
import com.safralogic.backend.shared.sync.IfMatchPrecondition;
import com.safralogic.backend.shared.sync.SyncTestSupport;
import com.safralogic.backend.shared.sync.SyncTestSupport.Hierarchy;

/**
 * A leitura do ZARC que falha dentro da edição do plantio, num Postgres de verdade e com as transações reais: o
 * adaptador do perfil lança IllegalStateException (manejo desconhecido no banco) dentro de @Transactional, e isso
 * marcaria a transação da operação para desfazer, perdendo a gravação (UnexpectedRollbackException). Com o ZARC em
 * transação própria, a operação é gravada e só o retrato fica vazio.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers(disabledWithoutDocker = true)
@Import({ CrossModulePortsTestConfig.class, UpdateOperationService.class, FindOperationService.class, OperationPersistenceAdapter.class,
        OperationQueryAdapter.class, OperationPersistenceMapperImpl.class, OperationDetailsMapperImpl.class,
        OperationAIMapperImpl.class, IfMatchPrecondition.class, PlantingProofRecorder.class,
        ZarcPlantingFacade.class, FieldZarcContextResolver.class, ZarcFieldProfileJpaAdapter.class,
        UpdateOperationZarcFailureTest.FixedClock.class })
@Transactional(propagation = Propagation.NOT_SUPPORTED) // a transação é a do serviço, como em produção
class UpdateOperationZarcFailureTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void postgres(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> ModuleSchemas.jdbcUrl(POSTGRES));
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "update");
        registry.add("spring.jpa.properties.hibernate.dialect", () -> "com.safralogic.backend.shared.infrastructure.persistence.ConvertedEnumWithoutCheckPostgreSQLDialect");
    }

    @TestConfiguration
    static class FixedClock {
        @Bean
        Clock clock() {
            return Clock.fixed(Instant.parse("2026-11-17T15:00:00Z"), ZoneId.of("America/Sao_Paulo"));
        }
    }

    @Autowired private UpdateOperationService updateService;
    @Autowired private OperationPersistenceAdapter persistence;
    @Autowired private OperationQueryAdapter query;
    @Autowired private OperationRepository repository;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private TestEntityManager em;
    @Autowired private PlatformTransactionManager tm;
    @MockitoBean private OperationAccessGuard cycleGuard;
    @MockitoBean private FieldFindPort fieldFindPort;
    // A fachada do ZARC também lê a janela inteira (assistente); este teste só exercita a avaliação da data.
    @MockitoBean private GetFieldPlantingWindowService windowService;
    @MockitoBean private FieldReader fieldReader;
    @MockitoBean private FieldActiveCycleReader activeCycleReader;
    @MockitoBean private ZarcCyclePlanReader planReader;
    @MockitoBean private OwnedCycleReader cycleReader;
    @MockitoBean private EvaluatePlantingService evaluateService;

    private Hierarchy ana;

    @BeforeEach
    void setup() {
        repository.deleteAll();
        jdbc.update("DELETE FROM zarc_field_profiles");
        ana = SyncTestSupport.persistHierarchy(em, tm, "ana");
        Field field = Field.builder().id(ana.fieldId()).area(BigDecimal.TEN).identification("A1").build();
        when(fieldFindPort.findById(anyLong())).thenReturn(Optional.of(field));
        when(fieldReader.findFieldById(ana.fieldId(), "ana"))
                .thenReturn(new FieldSummary(ana.fieldId(), null, null));
    }

    @Test
    @DisplayName("execute: leitura do ZARC falha (manejo desconhecido no banco): a operação é gravada e o retrato fica vazio")
    void execute_zarcReadFails_gravaOperationSemProof() {
        jdbc.update("INSERT INTO zarc_field_profiles (field_id, management_code) VALUES (?, 99)", ana.fieldId());
        Operation planting = persistence.save(Operation.builder().fieldId(ana.fieldId()).type(OperationType.PLANTING)
                .date(LocalDate.of(2026, 3, 21)).time(LocalTime.NOON).area(BigDecimal.ONE).createdBy("ana").build());

        Operation updated = updateService.execute(new UpdateOperationDomainRequest(planting.getId(), ana.fieldId(),
                null, OperationType.PLANTING, LocalDate.of(2026, 3, 25), LocalTime.NOON, BigDecimal.ONE, null, null,
                null, null, null, null, null, null, "ana", null, false));

        assertThat(updated.getZarcProof()).as("o ZARC falhou: sem retrato, nunca um retrato velho").isNull();
        Operation stored = query.findById(planting.getId()).orElseThrow();
        assertThat(stored.getDate()).isEqualTo(LocalDate.of(2026, 3, 25));
        assertThat(stored.getZarcProof()).isNull();
    }
}
