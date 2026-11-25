package com.safralogic.backend.shared.sync;

import com.safralogic.backend.shared.CrossModulePortsTestConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;
import com.safralogic.backend.modules.operation.infrastructure.adapter.OperationPersistenceAdapter;
import com.safralogic.backend.modules.operation.infrastructure.adapter.OperationQueryAdapter;
import com.safralogic.backend.modules.operation.infrastructure.repository.OperationRepository;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationAIMapperImpl;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationDetailsMapperImpl;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationPersistenceMapperImpl;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysisLayer;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.SoilAnalysisLayerRepository;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.adapter.SoilAnalysisLayerPersistenceAdapter;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.mapper.SoilAnalysisLayerPersistenceMapperImpl;
import com.safralogic.backend.shared.sync.SyncTestSupport.Hierarchy;

/** If-Match em operação e camada do laudo: 412 com ETag velho e, em dois PUT simultâneos, só um vence. */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:ifmatch-layer-op;DB_CLOSE_DELAY=-1;"
        + "INIT=CREATE DOMAIN IF NOT EXISTS JSONB AS JSON")
@Import({ CrossModulePortsTestConfig.class, IfMatchPrecondition.class, OperationPersistenceAdapter.class, OperationQueryAdapter.class,
        OperationPersistenceMapperImpl.class, OperationDetailsMapperImpl.class, OperationAIMapperImpl.class,
        SoilAnalysisLayerPersistenceAdapter.class, SoilAnalysisLayerPersistenceMapperImpl.class })
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class LayerAndOperationIfMatchTest {

    @Autowired private OperationPersistenceAdapter operations;
    @Autowired private OperationQueryAdapter operationQuery;
    @Autowired private OperationRepository operationRepository;
    @Autowired private SoilAnalysisLayerPersistenceAdapter layers;
    @Autowired private SoilAnalysisLayerRepository layerRepository;
    @Autowired private TestEntityManager em;
    @Autowired private PlatformTransactionManager tm;

    private Hierarchy ana;

    @BeforeEach
    void setup() {
        operationRepository.deleteAll();
        ana = SyncTestSupport.persistHierarchy(em, tm, "ana");
    }

    @AfterEach
    void clean() {
        layerRepository.deleteAll();
        RequestContextHolder.resetRequestAttributes();
    }

    private static void asRequest(String method, String ifMatch) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, "/api/v1/x/1");
        request.addHeader("If-Match", ifMatch);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }

    private Operation newOperation() {
        return operations.save(Operation.builder().fieldId(ana.fieldId()).type(OperationType.PLANTING)
                .date(LocalDate.of(2026, 3, 21)).time(LocalTime.NOON).area(BigDecimal.ONE).createdBy("ana").build());
    }

    @Test
    void operation_staleEtagGets412_currentOnePasses() {
        Operation saved = newOperation();
        String etag0 = ETags.of(saved.getCreatedAt(), saved.getUpdatedAt()).orElseThrow();

        asRequest("PUT", etag0);
        Operation first = operationQuery.findByIdAndUserId(saved.getId(), "ana").orElseThrow();
        first.reschedule(LocalDate.of(2026, 4, 1), LocalTime.NOON);
        Operation after = operations.update(first);
        assertThat(ETags.of(after.getCreatedAt(), after.getUpdatedAt()).orElseThrow()).isNotEqualTo(etag0);

        Operation second = operationQuery.findByIdAndUserId(saved.getId(), "ana").orElseThrow();
        second.reschedule(LocalDate.of(2026, 4, 2), LocalTime.NOON);
        assertThatThrownBy(() -> operations.update(second)).isInstanceOf(PreconditionFailedException.class);
        assertThat(operationQuery.findByIdAndUserId(saved.getId(), "ana").orElseThrow().getDate())
                .isEqualTo(LocalDate.of(2026, 4, 1));

        asRequest("PUT", ETags.of(after.getCreatedAt(), after.getUpdatedAt()).orElseThrow());
        second.reschedule(LocalDate.of(2026, 4, 3), LocalTime.NOON);
        assertThat(operations.update(second).getDate()).isEqualTo(LocalDate.of(2026, 4, 3));
    }

    @Test
    void operation_twoSimultaneousUpdatesWithTheSameEtag_exactlyOneWins() throws Exception {
        Operation saved = newOperation();
        String etag0 = ETags.of(saved.getCreatedAt(), saved.getUpdatedAt()).orElseThrow();
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<String>> futures = new ArrayList<>();
        for (int day : List.of(5, 6)) {
            futures.add(pool.submit(() -> {
                try {
                    asRequest("PUT", etag0);
                    Operation mine = operationQuery.findByIdAndUserId(saved.getId(), "ana").orElseThrow();
                    mine.reschedule(LocalDate.of(2026, 4, day), LocalTime.NOON);
                    start.await();
                    operations.update(mine);
                    return "ok";
                } catch (PreconditionFailedException e) {
                    return "412";
                } finally {
                    RequestContextHolder.resetRequestAttributes();
                }
            }));
        }
        start.countDown();
        List<String> outcomes = new ArrayList<>();
        for (Future<String> f : futures) {
            outcomes.add(f.get());
        }
        pool.shutdown();

        assertThat(outcomes).containsExactlyInAnyOrder("ok", "412");
    }

    @Test
    void layer_staleEtagGets412_andNothingIsWritten() {
        SoilAnalysisLayer saved = layers.save(SoilAnalysisLayer.builder().soilAnalysisId(1L).rowIndex(0)
                .potassium(new BigDecimal("0.3")).build());
        String etag0 = ETags.of(saved.getCreatedAt(), saved.getUpdatedAt()).orElseThrow();

        asRequest("PATCH", etag0);
        SoilAnalysisLayer first = layers.findById(saved.getId()).orElseThrow();
        SoilAnalysisLayer after = layers.save(first.toBuilder().potassium(new BigDecimal("0.4")).build());
        assertThat(ETags.of(after.getCreatedAt(), after.getUpdatedAt()).orElseThrow()).isNotEqualTo(etag0);

        SoilAnalysisLayer second = layers.findById(saved.getId()).orElseThrow();
        SoilAnalysisLayer changed = second.toBuilder().potassium(new BigDecimal("0.9")).build();
        assertThatThrownBy(() -> layers.save(changed)).isInstanceOf(PreconditionFailedException.class);
        assertThat(layers.findById(saved.getId()).orElseThrow().getPotassium()).isEqualByComparingTo("0.4");
    }
}
