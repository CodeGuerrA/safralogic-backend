package com.safralogic.backend.modules.farm.infrastructure.repository.mapper;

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
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.farm.domain.enums.FarmErrorCode;
import com.safralogic.backend.modules.farm.domain.port.FieldCountsByFarmReader;
import com.safralogic.backend.modules.field.application.exception.FieldBusinessException;
import com.safralogic.backend.modules.field.domain.enums.FieldErrorCode;

class FarmFieldCountEnricherTest {

    private final FieldCountsByFarmReader reader = mock(FieldCountsByFarmReader.class);
    private final FarmFieldCountEnricher enricher = new FarmFieldCountEnricher(reader);

    @Test
    void farmWithoutFields_getsZero_andTheBatchAsksThePortOnlyOnce() {
        Farm withFields = Farm.builder().id(1L).build();
        Farm withoutFields = Farm.builder().id(2L).build();
        when(reader.countActiveByFarmIds(List.of(1L, 2L))).thenReturn(Map.of(1L, 3));

        enricher.enrichAll(List.of(withFields, withoutFields));

        assertThat(withFields.getFieldCount()).isEqualTo(3);
        assertThat(withoutFields.getFieldCount()).isZero();
        verify(reader).countActiveByFarmIds(List.of(1L, 2L));
    }

    @Test
    void emptyBatch_doesNotCallThePort() {
        assertThat(enricher.enrichAll(List.of())).isEmpty();
        assertThat(enricher.countsByFarmId(List.of())).isEmpty();

        verifyNoInteractions(reader);
    }

    @Test
    void portFailure_becomesTheFarmReadError_notTheFieldOne() {
        FieldBusinessException failure = new FieldBusinessException(FieldErrorCode.FIELD_READ_FAILED, "falha", null);
        when(reader.countActiveByFarmIds(List.of(1L))).thenThrow(failure);

        assertThatThrownBy(() -> enricher.enrich(Farm.builder().id(1L).build()))
                .isInstanceOfSatisfying(FarmBusinessException.class,
                        e -> assertThat(e.getFarmErrorCode()).isEqualTo(FarmErrorCode.FARM_READ_FAILED))
                .hasCause(failure);
        assertThatThrownBy(() -> enricher.countsByFarmId(List.of(1L))).isInstanceOf(FarmBusinessException.class);
    }
}
