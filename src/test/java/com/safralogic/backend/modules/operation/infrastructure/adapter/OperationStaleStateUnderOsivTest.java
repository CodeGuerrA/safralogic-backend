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
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;

import jakarta.persistence.EntityManagerFactory;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.event.EventListener;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.orm.jpa.EntityManagerHolder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.port.FieldFindPort;
import com.safralogic.backend.modules.operation.application.event.OperationCompletedEvent;
import com.safralogic.backend.modules.operation.application.service.FinalizeOperationService;
import com.safralogic.backend.modules.operation.application.service.FindOperationService;
import com.safralogic.backend.modules.operation.application.service.OperationAccessGuard;
import com.safralogic.backend.modules.operation.application.service.PlantingProofRecorder;
import com.safralogic.backend.modules.operation.application.service.RescheduleOperationService;
import com.safralogic.backend.modules.operation.application.service.UpdateOperationService;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.enums.OperationStatus;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;
import com.safralogic.backend.modules.operation.domain.exception.OperationStateException;
import com.safralogic.backend.modules.operation.infrastructure.repository.OperationRepository;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationAIMapperImpl;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationDetailsMapperImpl;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationPersistenceMapperImpl;
import com.safralogic.backend.modules.zarc.application.facade.PlantingEvaluator;
import com.safralogic.backend.modules.zarc.domain.dto.PlantingEvaluation;
import com.safralogic.backend.shared.sync.ETags;
import com.safralogic.backend.shared.sync.IfMatchPrecondition;
import com.safralogic.backend.shared.sync.PreconditionFailedException;
import com.safralogic.backend.shared.sync.SyncTestSupport;
import com.safralogic.backend.shared.sync.SyncTestSupport.Hierarchy;

/**
 * Com o OSIV ligado (padrão do Spring Boot) a requisição inteira usa um EntityManager só: a leitura inicial, fora da
 * transação, deixa a operação guardada nele, e a leitura com trava (SELECT ... FOR UPDATE) devolvia essa instância
 * SEM recarregar, então ler-alterar-gravar rodava sobre estado velho. Aqui o OSIV é simulado prendendo um
 * EntityManager à thread, e "a outra requisição" roda inteira numa segunda thread, na janela entre a leitura e a
 * trava (o gancho no avaliador do ZARC, que roda ali). Postgres de verdade.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers(disabledWithoutDocker = true)
@Import({ CrossModulePortsTestConfig.class, UpdateOperationService.class, RescheduleOperationService.class, FinalizeOperationService.class,
        FindOperationService.class, OperationPersistenceAdapter.class, OperationQueryAdapter.class,
        OperationPersistenceMapperImpl.class, OperationDetailsMapperImpl.class, OperationAIMapperImpl.class,
        IfMatchPrecondition.class, PlantingProofRecorder.class, OperationStaleStateUnderOsivTest.TestBeans.class })
@Transactional(propagation = Propagation.NOT_SUPPORTED) // as transações são as dos serviços, como em produção
class OperationStaleStateUnderOsivTest {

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

    /** A cada chamada, roda (se houver) a próxima "outra requisição" inteira numa thread à parte e espera ela fechar. */
    static class WindowEvaluator implements PlantingEvaluator {
        final ConcurrentLinkedQueue<Runnable> otherRequests = new ConcurrentLinkedQueue<>();
        final AtomicInteger calls = new AtomicInteger();
        /** Só a thread da requisição sob teste abre a janela; a "outra requisição" também avalia, sem disparar nada. */
        volatile Thread requestThread;

        @Override
        public PlantingEvaluation evaluate(Long fieldId, String userId, LocalDate date) {
            calls.incrementAndGet();
            Runnable other = Thread.currentThread() == requestThread ? otherRequests.poll() : null;
            if (other != null) {
                Thread thread = new Thread(other);
                thread.start();
                try {
                    thread.join();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException(e);
                }
            }
            return PlantingEvaluation.planMissing(date);
        }
    }

    static class CompletedEvents {
        final AtomicInteger count = new AtomicInteger();

        @EventListener
        public void on(OperationCompletedEvent event) {
            count.incrementAndGet();
        }
    }

    @TestConfiguration
    static class TestBeans {
        @Bean
        Clock clock() {
            return Clock.fixed(Instant.parse("2026-11-17T15:00:00Z"), ZoneId.of("America/Sao_Paulo"));
        }

        @Bean
        WindowEvaluator windowEvaluator() {
            return new WindowEvaluator();
        }

        @Bean
        CompletedEvents completedEvents() {
            return new CompletedEvents();
        }
    }

    @Autowired private RescheduleOperationService rescheduleService;
    @Autowired private FinalizeOperationService finalizeService;
    @Autowired private OperationPersistenceAdapter persistence;
    @Autowired private OperationQueryAdapter query;
    @Autowired private OperationRepository repository;
    @Autowired private TestEntityManager em;
    @Autowired private PlatformTransactionManager tm;
    @Autowired private EntityManagerFactory emf;
    @Autowired private WindowEvaluator evaluator;
    @Autowired private CompletedEvents completedEvents;
    @MockitoBean private OperationAccessGuard cycleGuard;
    @MockitoBean private FieldFindPort fieldFindPort;

    private Long plantingId;

    @BeforeEach
    void setup() {
        repository.deleteAll();
        completedEvents.count.set(0);
        evaluator.calls.set(0);
        evaluator.otherRequests.clear();
        evaluator.requestThread = Thread.currentThread();
        Hierarchy ana = SyncTestSupport.persistHierarchy(em, tm, "ana");
        when(fieldFindPort.findById(anyLong())).thenReturn(
                Optional.of(Field.builder().id(ana.fieldId()).area(BigDecimal.TEN).identification("A1").build()));
        plantingId = persistence.save(Operation.builder().fieldId(ana.fieldId()).type(OperationType.PLANTING)
                .date(LocalDate.of(2026, 3, 21)).time(LocalTime.NOON).area(BigDecimal.ONE).createdBy("ana").build())
                .getId();
    }

    @AfterEach
    void clean() {
        RequestContextHolder.resetRequestAttributes();
    }

    /** Uma requisição web com OSIV: um EntityManager preso à thread do começo ao fim, como o OpenEntityManagerInView. */
    private <T> T asOsivRequest(Callable<T> request) throws Exception {
        TransactionSynchronizationManager.bindResource(emf, new EntityManagerHolder(emf.createEntityManager()));
        try {
            return request.call();
        } finally {
            ((EntityManagerHolder) TransactionSynchronizationManager.unbindResource(emf)).getEntityManager().close();
        }
    }

    private Operation stored() {
        return query.findById(plantingId).orElseThrow();
    }

    @Test
    void reschedule_whileAnotherRequestFinalizes_isRefusedAndLeavesTheFinalizedOperationIntact() {
        evaluator.otherRequests.add(() -> finalizeService.execute(plantingId, "ana", "Plantado"));

        assertThatThrownBy(() -> asOsivRequest(() -> rescheduleService.execute("ana", plantingId,
                LocalDate.of(2026, 3, 28), LocalTime.NOON))).isInstanceOf(OperationStateException.class);

        Operation db = stored();
        assertThat(db.getStatus()).isEqualTo(OperationStatus.COMPLETED);
        assertThat(db.getCompletionNotes()).isEqualTo("Plantado");
        assertThat(db.getDate()).isEqualTo(LocalDate.of(2026, 3, 21));
    }

    @Test
    void finalizeTwiceAtOnce_publishesTheCompletedEventOnlyOnce() throws Exception {
        evaluator.otherRequests.add(() -> finalizeService.execute(plantingId, "ana", "Plantado"));

        asOsivRequest(() -> finalizeService.execute(plantingId, "ana", "Plantado"));

        assertThat(stored().getStatus()).isEqualTo(OperationStatus.COMPLETED);
        assertThat(completedEvents.count.get()).isEqualTo(1);
    }

    @Test
    void ifMatchWithTheOldEtag_inTheWindowBetweenReadAndLock_isRefused() throws Exception {
        asOsivRequest(() -> {
            Operation read = query.findByIdAndUserId(plantingId, "ana").orElseThrow();
            String oldEtag = ETags.of(read.getCreatedAt(), read.getUpdatedAt()).orElseThrow();

            // Outra requisição muda a operação depois da leitura e antes da trava.
            Thread other = new Thread(() -> rescheduleService.execute("ana", plantingId, LocalDate.of(2026, 4, 1),
                    LocalTime.NOON));
            other.start();
            other.join();

            MockHttpServletRequest put = new MockHttpServletRequest("PUT", "/api/v1/operations/" + plantingId);
            put.addHeader("If-Match", oldEtag);
            RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(put));
            read.reschedule(LocalDate.of(2026, 5, 1), LocalTime.NOON);

            assertThatThrownBy(() -> persistence.update(read)).isInstanceOf(PreconditionFailedException.class);
            return null;
        });

        assertThat(stored().getDate()).isEqualTo(LocalDate.of(2026, 4, 1));
    }

    @Test
    void finalize_whenTheDateChangesBetweenEvaluationAndLock_evaluatesAgainAndKeepsTheRightProof() throws Exception {
        evaluator.otherRequests
                .add(() -> rescheduleService.execute("ana", plantingId, LocalDate.of(2026, 3, 28), LocalTime.NOON));

        asOsivRequest(() -> finalizeService.execute(plantingId, "ana", "Plantado"));

        Operation db = stored();
        assertThat(db.getStatus()).isEqualTo(OperationStatus.COMPLETED);
        assertThat(db.getDate()).isEqualTo(LocalDate.of(2026, 3, 28));
        assertThat(db.getZarcProof()).as("retrato da data nova, não nulo").isNotNull();
        // finalizar (data velha), remarcar da outra requisição, finalizar de novo (data nova)
        assertThat(evaluator.calls.get()).isEqualTo(3);
        assertThat(completedEvents.count.get()).isEqualTo(1);
    }

    @Test
    void finalize_whenTheDateChangesAgainOnTheRetry_failsVisiblyAndWritesNothing() {
        evaluator.otherRequests
                .add(() -> rescheduleService.execute("ana", plantingId, LocalDate.of(2026, 3, 28), LocalTime.NOON));
        evaluator.otherRequests
                .add(() -> rescheduleService.execute("ana", plantingId, LocalDate.of(2026, 4, 4), LocalTime.NOON));

        assertThatThrownBy(() -> asOsivRequest(() -> finalizeService.execute(plantingId, "ana", "Plantado")))
                .isInstanceOf(PreconditionFailedException.class);

        Operation db = stored();
        assertThat(db.getStatus()).isEqualTo(OperationStatus.PENDING);
        assertThat(db.getDate()).isEqualTo(LocalDate.of(2026, 4, 4));
        assertThat(completedEvents.count.get()).isZero();
    }
}
