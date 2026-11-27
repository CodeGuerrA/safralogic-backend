package com.safralogic.backend.modules.agrocalculator.application.facade;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import com.safralogic.backend.modules.agrocalculator.application.document.SoilCalculationDocumentAssembler;
import com.safralogic.backend.modules.agrocalculator.application.service.ListSoilCalculationsService;
import com.safralogic.backend.modules.agrocalculator.domain.dto.SoilCalculationHistoryItem;
import com.safralogic.backend.modules.agrocalculator.domain.entity.SoilCalculation;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;
import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.domain.enums.FieldErrorCode;

/**
 * O histórico de cálculos para quem lê de fora do módulo: o dono do talhão é conferido pelo serviço de listagem (outra
 * conta recebe "não encontrado" e nada é lido), e o resultado sai com os rótulos em português do documento do cálculo.
 */
class SoilCalculationQueryFacadeTest {

    private final ListSoilCalculationsService listService = mock(ListSoilCalculationsService.class);
    private final SoilCalculationQueryFacade facade = new SoilCalculationQueryFacade(listService,
            new SoilCalculationDocumentAssembler());

    private static SoilCalculation calculation(Map<String, Object> result) {
        return SoilCalculation.builder().id(1L).fieldId(3L).method(AgronomicMethod.LIMING_ALUMINUM_CALCIUM_MAGNESIUM)
                .methodName("Calagem por Al, Ca e Mg").formula("NC = ...").source("Boletim 100")
                .result(result).createdAt(LocalDateTime.of(2026, 11, 20, 9, 30)).build();
    }

    @Test
    void recentHistory_readsWithTheUserAndTheLimit_keepingTheOrderTheServiceGave() {
        when(listService.execute(any(), any(), any())).thenReturn(new PageImpl<>(List.of(
                calculation(Map.of("dosePerHectareTons", 2.5)), calculation(Map.of("dosePerHectareTons", 1)))));

        List<SoilCalculationHistoryItem> items = facade.recentHistory(3L, "dono", 10);

        verify(listService).execute(3L, "dono", PageRequest.of(0, 10));
        assertThat(items).hasSize(2);
        assertThat(items.get(0).results().get(0).text()).isEqualTo("2,5");
        assertThat(items.get(1).results().get(0).text()).isEqualTo("1");
    }

    @Test
    void recentHistory_showsTheResultWithThePortugueseLabelAndUnit_neverTheTechnicalKey() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("dosePerHectareTons", 2.5);
        result.put("totalTons", 300);
        result.put("limeTonsPerHectare", 9.9);
        result.put("steps", List.of(Map.of("label", "x")));
        when(listService.execute(any(), any(), any())).thenReturn(new PageImpl<>(List.of(calculation(result))));

        SoilCalculationHistoryItem item = facade.recentHistory(3L, "dono", 10).get(0);

        assertThat(item.results()).containsExactly(
                new SoilCalculationHistoryItem.ResultValue("Dose de calcário a aplicar", "2,5", "t/ha"),
                new SoilCalculationHistoryItem.ResultValue("Calcário para a área", "300", "t"));
        assertThat(item.methodName()).isEqualTo("Calagem por Al, Ca e Mg");
        assertThat(item.createdAt()).isEqualTo(LocalDateTime.of(2026, 11, 20, 9, 30));
    }

    @Test
    void recentHistory_withoutAResult_hasNoResultValues() {
        when(listService.execute(any(), any(), any())).thenReturn(new PageImpl<>(List.of(calculation(null))));

        assertThat(facade.recentHistory(3L, "dono", 10).get(0).results()).isEmpty();
    }

    @Test
    void recentHistory_ofAnotherUsersField_isNotFound_andReadsNothing() {
        when(listService.execute(any(), any(), any())).thenThrow(
                new FieldNotFoundException(FieldErrorCode.FIELD_NOT_FOUND, "Talhão não encontrado", 3L));

        assertThatThrownBy(() -> facade.recentHistory(3L, "outro", 10)).isInstanceOf(FieldNotFoundException.class);
    }
}
