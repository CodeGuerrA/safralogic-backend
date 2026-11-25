package com.safralogic.backend.modules.agrocalculator.infrastructure.repository.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import com.safralogic.backend.modules.sync.application.facade.SyncDeletionRecorder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;

import com.safralogic.backend.modules.agrocalculator.domain.entity.SoilCalculation;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilReportOrigin;
import com.safralogic.backend.modules.agrocalculator.infrastructure.repository.SoilCalculationRepository;
import com.safralogic.backend.modules.agrocalculator.infrastructure.repository.mapper.SoilCalculationPersistenceMapperImpl;

/**
 * O snapshot do cálculo no banco (CALC-11): premissas e origem do laudo voltam iguais
 * ao que foi gravado, e a exportação do talhão lê todos os cálculos, do mais novo ao
 * mais antigo, sem paginação.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:soil-calculations;DB_CLOSE_DELAY=-1;"
        + "INIT=CREATE DOMAIN IF NOT EXISTS JSONB AS JSON")
@Import({ SoilCalculationPersistenceAdapter.class, SoilCalculationPersistenceMapperImpl.class })
class SoilCalculationPersistenceAdapterTest {

    @MockitoBean private SyncDeletionRecorder syncDeletions; // a lápide tem teste próprio, no Postgres
    @Autowired private SoilCalculationPersistenceAdapter adapter;
    @Autowired private SoilCalculationRepository repository;

    @AfterEach
    void clean() {
        repository.deleteAll();
    }

    private SoilCalculation calculation(Long fieldId, SoilReportOrigin origin) {
        return SoilCalculation.of(fieldId, null, AgronomicMethod.LIMING_BASE_SATURATION,
                Map.of("targetBaseSaturation", new BigDecimal("70")),
                Map.of("dosePerHectareTons", new BigDecimal("3.00")), origin, "user-1");
    }

    @Test
    void assumptionsAndReportOrigin_roundTrip() {
        SoilReportOrigin origin = new SoilReportOrigin(3L, 30L, "laudo.pdf", "Lab X", 0, 20, null, 0);

        SoilCalculation saved = adapter.save(calculation(7L, origin));
        SoilCalculation found = adapter.findById(saved.getId()).orElseThrow();

        assertThat(found.getAssumptions()).isEqualTo(AgronomicMethod.LIMING_BASE_SATURATION.getAssumptions());
        assertThat(found.getReportOrigin()).isEqualTo(origin);
    }

    /* A escala faz parte da recomendação: 3.00 t/ha não pode voltar do banco como 3.0. */
    @Test
    void resultNumbers_keepTheirScale() {
        SoilCalculation saved = adapter.save(calculation(7L, null));

        Object dose = adapter.findById(saved.getId()).orElseThrow().getResult().get("dosePerHectareTons");

        assertThat(dose).isInstanceOf(BigDecimal.class);
        assertThat(dose.toString()).isEqualTo("3.00");
    }

    @Test
    void listAllByField_onlyThisField_newestFirst() {
        SoilCalculation first = adapter.save(calculation(7L, null));
        SoilCalculation second = adapter.save(calculation(7L, null));
        adapter.save(calculation(8L, null));

        List<SoilCalculation> all = adapter.listAllByField(7L);

        assertThat(all).extracting(SoilCalculation::getId).containsExactly(second.getId(), first.getId());
    }

    /* Reprocessar o laudo troca só os automáticos dele: o manual e os de outro laudo ficam. */
    @Test
    void deleteGeneratedAutomatically_onlyThisReportsAutomaticOnes() {
        SoilReportOrigin laudo3 = new SoilReportOrigin(3L, 30L, "a.pdf", "Lab", 0, 20, null, 0);
        SoilReportOrigin laudo4 = new SoilReportOrigin(4L, 40L, "b.pdf", "Lab", 0, 20, null, 0);
        SoilCalculation automatico = adapter.save(
                calculation(7L, laudo3).toBuilder().generatedAutomatically(true).build());
        SoilCalculation manual = adapter.save(calculation(7L, laudo3));
        SoilCalculation outroLaudo = adapter.save(
                calculation(7L, laudo4).toBuilder().generatedAutomatically(true).build());

        adapter.deleteGeneratedAutomatically(3L);

        assertThat(adapter.listAllByField(7L)).extracting(SoilCalculation::getId)
                .containsExactlyInAnyOrder(manual.getId(), outroLaudo.getId())
                .doesNotContain(automatico.getId());
    }
}
