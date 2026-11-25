package com.safralogic.backend.modules.soilanalysis.infrastructure.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.TimeZone;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.soilanalysis.api.dto.response.SoilAnalysisLayerResponse;
import com.safralogic.backend.modules.soilanalysis.api.mapper.SoilAnalysisApiMapperImpl;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.entity.SoilAnalysisLayerJpaEntity;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.mapper.SoilAnalysisLayerPersistenceMapperImpl;
import com.safralogic.backend.shared.util.BrazilDateTime;

/**
 * A camada do laudo passa a guardar quando foi criada e alterada (a revisão corrige valores por camada,
 * e o feed de sincronização do app depende da data), e a resposta da API traz as duas.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:layer-timestamps;DB_CLOSE_DELAY=-1;"
        + "INIT=CREATE DOMAIN IF NOT EXISTS JSONB AS JSON")
@Import({ SoilAnalysisLayerPersistenceMapperImpl.class, SoilAnalysisApiMapperImpl.class })
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class SoilAnalysisLayerTimestampsTest {

    @Autowired private SoilAnalysisLayerRepository repository;
    @Autowired private SoilAnalysisLayerPersistenceMapperImpl persistenceMapper;
    @Autowired private SoilAnalysisApiMapperImpl apiMapper;

    @AfterEach
    void clean() {
        repository.deleteAll();
    }

    private SoilAnalysisLayerJpaEntity newLayer() {
        return repository.save(SoilAnalysisLayerJpaEntity.builder().soilAnalysisId(1L).rowIndex(0)
                .potassium(new BigDecimal("0.3")).build());
    }

    @Test
    void creating_setsCreatedAt_andLeavesUpdatedAtEmpty() {
        SoilAnalysisLayerJpaEntity saved = newLayer();

        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getUpdatedAt()).isNull();
    }

    @Test
    void correctingAValue_setsUpdatedAt_andKeepsCreatedAt() {
        SoilAnalysisLayerJpaEntity saved = newLayer();
        var createdAt = saved.getCreatedAt();

        saved.setPotassium(new BigDecimal("0.4"));
        repository.saveAndFlush(saved);

        SoilAnalysisLayerJpaEntity row = repository.findById(saved.getId()).orElseThrow();
        assertThat(row.getUpdatedAt()).isNotNull();
        assertThat(row.getCreatedAt()).isEqualTo(createdAt);
    }

    @Test
    void createdAtFollowsTheBrazilianClockEvenWhenTheJvmRunsInUtc() {
        TimeZone original = TimeZone.getDefault();
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        try {
            LocalDateTime createdAt = newLayer().getCreatedAt();

            assertThat(Duration.between(createdAt, LocalDateTime.now(BrazilDateTime.ZONE)).abs())
                    .isLessThan(Duration.ofMinutes(2));
        } finally {
            TimeZone.setDefault(original);
        }
    }

    @Test
    void theResponseCarriesBothDates() {
        SoilAnalysisLayerJpaEntity saved = newLayer();
        saved.setPotassium(new BigDecimal("0.4"));
        repository.saveAndFlush(saved);

        SoilAnalysisLayerResponse response = apiMapper
                .toLayerResponse(persistenceMapper.toDomainEntity(repository.findById(saved.getId()).orElseThrow()));

        assertThat(response.createdAt()).isNotNull();
        assertThat(response.updatedAt()).isNotNull();
    }
}
