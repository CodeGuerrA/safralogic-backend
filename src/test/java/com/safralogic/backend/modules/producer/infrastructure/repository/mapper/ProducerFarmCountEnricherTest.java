package com.safralogic.backend.modules.producer.infrastructure.repository.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.farm.application.exception.FarmBusinessException;
import com.safralogic.backend.modules.farm.domain.enums.FarmErrorCode;
import com.safralogic.backend.modules.producer.application.exception.ProducerBusinessException;
import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.producer.domain.enums.ProducerErrorCode;
import com.safralogic.backend.modules.producer.domain.port.FarmCountsByProducerReader;

class ProducerFarmCountEnricherTest {

    private final FarmCountsByProducerReader reader = mock(FarmCountsByProducerReader.class);
    private final ProducerFarmCountEnricher enricher = new ProducerFarmCountEnricher(reader);

    @Test
    void producerWithoutFarms_getsZero_andTheBatchAsksThePortOnlyOnce() {
        Producer withFarms = Producer.builder().id(1L).build();
        Producer withoutFarms = Producer.builder().id(2L).build();
        when(reader.countActiveByProducerIds(List.of(1L, 2L))).thenReturn(Map.of(1L, 4));

        enricher.enrichAll(List.of(withFarms, withoutFarms));

        assertThat(withFarms.getFarmCount()).isEqualTo(4);
        assertThat(withoutFarms.getFarmCount()).isZero();
        verify(reader).countActiveByProducerIds(List.of(1L, 2L));
    }

    @Test
    void emptyBatch_doesNotCallThePort() {
        assertThat(enricher.enrichAll(List.of())).isEmpty();
        assertThat(enricher.countsByProducerId(List.of())).isEmpty();

        verifyNoInteractions(reader);
    }

    @Test
    void portFailure_becomesTheProducerReadError_notTheFarmOne() {
        FarmBusinessException failure = new FarmBusinessException(FarmErrorCode.FARM_READ_FAILED, "falha", null);
        when(reader.countActiveByProducerIds(List.of(1L))).thenThrow(failure);

        assertThatThrownBy(() -> enricher.enrich(Producer.builder().id(1L).build()))
                .isInstanceOfSatisfying(ProducerBusinessException.class,
                        e -> assertThat(e.getProducerErrorCode()).isEqualTo(ProducerErrorCode.PRODUCER_READ_FAILED))
                .hasCause(failure);
        assertThatThrownBy(() -> enricher.countsByProducerId(List.of(1L)))
                .isInstanceOf(ProducerBusinessException.class);
    }
}
