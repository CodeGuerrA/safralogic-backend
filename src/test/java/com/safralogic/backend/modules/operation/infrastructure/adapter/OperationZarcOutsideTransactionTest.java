package com.safralogic.backend.modules.operation.infrastructure.adapter;

import com.safralogic.backend.shared.CrossModulePortsTestConfig;
import static org.assertj.core.api.Assertions.assertThat;
import com.safralogic.backend.shared.testsupport.ModuleSchemas;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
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
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.port.FieldFindPort;
import com.safralogic.backend.modules.operation.application.exception.OperationNotFoundException;
import com.safralogic.backend.modules.operation.application.service.FinalizeOperationService;
import com.safralogic.backend.modules.operation.application.service.FindOperationService;
import com.safralogic.backend.modules.operation.application.service.OperationAccessGuard;
import com.safralogic.backend.modules.operation.application.service.PlantingProofRecorder;
import com.safralogic.backend.modules.operation.application.service.RescheduleOperationService;
import com.safralogic.backend.modules.operation.application.service.UpdateOperationService;
import com.safralogic.backend.modules.operation.domain.dto.request.UpdateOperationDomainRequest;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;
import com.safralogic.backend.modules.operation.infrastructure.repository.OperationRepository;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationAIMapperImpl;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationDetailsMapperImpl;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationPersistenceMapperImpl;
import com.safralogic.backend.modules.zarc.application.facade.PlantingEvaluator;
import com.safralogic.backend.modules.zarc.domain.dto.PlantingEvaluation;
import com.safralogic.backend.shared.sync.IfMatchPrecondition;
import com.safralogic.backend.shared.sync.SyncTestSupport;
import com.safralogic.backend.shared.sync.SyncTestSupport.Hierarchy;

/**
 * Editar, remarcar e finalizar um plantio avaliam o ZARC SEM transação ativa: a avaliação vem antes da transação
 * que trava a operação, então a requisição nunca segura duas conexões do pool ao mesmo tempo (esgotamento do pool
 * pelo REQUIRES_NEW dentro do lock). Postgres de verdade, com as transações reais. Operação de outra conta segue
 * dando 404, sem avaliar nada.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers(disabledWithoutDocker = true)
@Import({ CrossModulePortsTestConfig.class, UpdateOperationService.class, RescheduleOperationService.class, FinalizeOperationService.class,
        FindOperationService.class, OperationPersistenceAdapter.class, OperationQueryAdapter.class,
        OperationPersistenceMapperImpl.class, OperationDetailsMapperImpl.class, OperationAIMapperImpl.class,
        IfMatchPrecondition.class, PlantingProofRecorder.class, OperationZarcOutsideTransactionTest.TestBeans.class })
@Transactional(propagation = Propagation.NOT_SUPPORTED) // a transação é a do serviço, como em produção
class OperationZarcOutsideTransactionTest {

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

    /** Dublê do ZARC: registra se havia transação ativa na hora da chamada. */
    static class RecordingEvaluator implements PlantingEvaluator {
        final List<Boolean> transactionActive = new ArrayList<>();

        @Override
        public PlantingEvaluation evaluate(Long fieldId, String userId, LocalDate date) {
            transactionActive.add(TransactionSynchronizationManager.isActualTransactionActive());
            return PlantingEvaluation.planMissing(date);
        }
    }

    @TestConfiguration
    static class TestBeans {
        @Bean
        Clock clock() {
            return Clock.fixed(Instant.parse("2026-11-17T15:00:00Z"), ZoneId.of("America/Sao_Paulo"));
        }

        @Bean
        RecordingEvaluator evaluator() {
            return new RecordingEvaluator();
        }
    }

    @Autowired private UpdateOperationService updateService;
    @Autowired private RescheduleOperationService rescheduleService;
    @Autowired private FinalizeOperationService finalizeService;
    @Autowired private OperationPersistenceAdapter persistence;
    @Autowired private OperationQueryAdapter query;
    @Autowired private OperationRepository repository;
    @Autowired private TestEntityManager em;
    @Autowired private PlatformTransactionManager tm;
    @Autowired private RecordingEvaluator evaluator;
    @MockitoBean private OperationAccessGuard cycleGuard;
    @MockitoBean private FieldFindPort fieldFindPort;

    private Hierarchy ana;
    private Long plantingId;

    @BeforeEach
    void setup() {
        repository.deleteAll();
        evaluator.transactionActive.clear();
        ana = SyncTestSupport.persistHierarchy(em, tm, "ana");
        SyncTestSupport.persistHierarchy(em, tm, "bruno");
        when(fieldFindPort.findById(anyLong())).thenReturn(
                Optional.of(Field.builder().id(ana.fieldId()).area(BigDecimal.TEN).identification("A1").build()));
        plantingId = persistence.save(Operation.builder().fieldId(ana.fieldId()).type(OperationType.PLANTING)
                .date(LocalDate.of(2026, 3, 21)).time(LocalTime.NOON).area(BigDecimal.ONE).createdBy("ana").build())
                .getId();
    }

    @Test
    @DisplayName("Editar o plantio avalia o ZARC sem transação ativa e grava o retrato")
    void update_avaliaForaDaTransacao() {
        Operation updated = updateService.execute(new UpdateOperationDomainRequest(plantingId, ana.fieldId(), null,
                OperationType.PLANTING, LocalDate.of(2026, 3, 25), LocalTime.NOON, BigDecimal.ONE, null, null, null,
                null, null, null, null, null, "ana", null, false));

        assertThat(evaluator.transactionActive).containsExactly(false);
        assertThat(updated.getZarcProof().status()).isEqualTo("PLAN_MISSING");
        assertThat(query.findById(plantingId).orElseThrow().getZarcProof()).isNotNull();
    }

    @Test
    @DisplayName("Remarcar o plantio avalia o ZARC sem transação ativa e grava o retrato")
    void reschedule_avaliaForaDaTransacao() {
        Operation moved = rescheduleService.execute("ana", plantingId, LocalDate.of(2026, 3, 28), LocalTime.NOON);

        assertThat(evaluator.transactionActive).containsExactly(false);
        assertThat(moved.getZarcProof().status()).isEqualTo("PLAN_MISSING");
        assertThat(query.findById(plantingId).orElseThrow().getZarcProof()).isNotNull();
    }

    @Test
    @DisplayName("Finalizar o plantio avalia o ZARC sem transação ativa e grava o retrato")
    void finalize_avaliaForaDaTransacao() {
        Operation done = finalizeService.execute(plantingId, "ana", "Plantado em todo o talhão");

        assertThat(evaluator.transactionActive).containsExactly(false);
        assertThat(done.getZarcProof().status()).isEqualTo("PLAN_MISSING");
        assertThat(query.findById(plantingId).orElseThrow().getZarcProof()).isNotNull();
    }

    @Test
    @DisplayName("Operação de outra conta: 404 igual ao de antes e o ZARC nem é chamado")
    void outraConta_404SemAvaliar() {
        assertThatThrownBy(() -> rescheduleService.execute("bruno", plantingId, LocalDate.of(2026, 3, 28),
                LocalTime.NOON)).isInstanceOf(OperationNotFoundException.class);
        assertThatThrownBy(() -> finalizeService.execute(plantingId, "bruno", "Relato"))
                .isInstanceOf(OperationNotFoundException.class);
        assertThatThrownBy(() -> updateService.execute(new UpdateOperationDomainRequest(plantingId, ana.fieldId(),
                null, OperationType.PLANTING, LocalDate.of(2026, 3, 25), LocalTime.NOON, BigDecimal.ONE, null, null,
                null, null, null, null, null, null, "bruno", null, false)))
                .isInstanceOf(OperationNotFoundException.class);

        assertThat(evaluator.transactionActive).isEmpty();
    }
}
