package com.safralogic.backend.modules.agrocalculator.infrastructure.repository.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.safralogic.backend.modules.sync.application.facade.SyncDeletionRecorder;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.agrocalculator.domain.entity.SoilCalculation;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;
import com.safralogic.backend.modules.agrocalculator.infrastructure.repository.SoilCalculationRepository;
import com.safralogic.backend.modules.agrocalculator.infrastructure.repository.mapper.SoilCalculationPersistenceMapperImpl;
import com.safralogic.backend.shared.sync.DuplicateClientRequestException;
import com.safralogic.backend.shared.sync.IdempotentCreation;
import com.safralogic.backend.shared.sync.SyncTestSupport;

/** Cálculo salvo pelo app: a constraint barra o reenvio, a busca é do dono, e 240 envios concorrentes dão um só. */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:soil-calc-client-request;DB_CLOSE_DELAY=-1;"
        + "INIT=CREATE DOMAIN IF NOT EXISTS JSONB AS JSON")
@Import({ SoilCalculationPersistenceAdapter.class, SoilCalculationPersistenceMapperImpl.class })
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class SoilCalculationClientRequestIdTest {

    @MockitoBean private SyncDeletionRecorder syncDeletions; // a lápide tem teste próprio

    private final UUID key = UUID.randomUUID();

    @Autowired private SoilCalculationPersistenceAdapter adapter;
    @Autowired private SoilCalculationRepository repository;

    @AfterEach
    void clean() {
        repository.deleteAll();
    }

    private SoilCalculation calculation(String createdBy, UUID requestId) {
        return SoilCalculation.of(7L, null, AgronomicMethod.LIMING_BASE_SATURATION,
                Map.of("targetBaseSaturation", new BigDecimal("70")),
                Map.of("dosePerHectareTons", new BigDecimal("3.00")), null, createdBy)
                .toBuilder().clientRequestId(requestId).build();
    }

    @Test
    void findsTheCalculationOnlyForTheUserThatSavedIt() {
        adapter.save(calculation("ana", key));

        assertThat(adapter.findByCreatorAndClientRequestId("ana", key)).isPresent();
        assertThat(adapter.findByCreatorAndClientRequestId("bruno", key)).isEmpty();
    }

    @Test
    void sameUserSameKey_isRejectedByTheConstraint_otherUserMayReuseTheUuid() {
        adapter.save(calculation("ana", key));

        assertThatThrownBy(() -> adapter.save(calculation("ana", key)))
                .isInstanceOf(DuplicateClientRequestException.class);
        adapter.save(calculation("bruno", key));
        adapter.save(calculation("ana", null));
        adapter.save(calculation("ana", null));

        assertThat(repository.count()).isEqualTo(4);
    }

    @Test
    void sameKeySentConcurrently_savesOneCalculationAndNeverFails() throws Exception {
        var results = SyncTestSupport.sendConcurrently(240, () -> IdempotentCreation.run(key,
                () -> adapter.findByCreatorAndClientRequestId("ana", key), c -> true,
                () -> adapter.save(calculation("ana", key))));

        assertThat(results.stream().map(r -> r.value().getId()).distinct()).hasSize(1);
        assertThat(results.stream().filter(r -> r.created()).count()).isEqualTo(1);
        assertThat(repository.count()).isEqualTo(1);
    }
}
