package com.safralogic.backend.modules.ai.infrastructure.agent.tools.agronomy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.MonthDay;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;

import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation.FieldNameResolver;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.soilcalculation.SoilCalculationFormatter;
import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.enums.FieldErrorCode;
import com.safralogic.backend.modules.zarc.application.facade.PlantingWindowReader;
import com.safralogic.backend.modules.zarc.domain.dto.PlantingWindowSummary;
import com.safralogic.backend.modules.zarc.domain.enums.PlantingWindowStatus;

/** A janela inteira do ZARC pelo chat: o dono vem do servidor, só leitura e o texto vai direto à pessoa. */
class PlantingWindowToolsTest {

    private static final String USER = "kc-dono";

    private final List<String> events = new ArrayList<>();
    private final ToolCallEventBus bus = new ToolCallEventBus() {
        @Override
        public void emit(String requestId, String eventJson) {
            events.add(eventJson);
        }
    };
    private final FieldNameResolver resolver = mock(FieldNameResolver.class);
    private final PlantingWindowReader reader = mock(PlantingWindowReader.class);
    private final PlantingWindowTools tools = new PlantingWindowTools(resolver, reader, new SoilCalculationFormatter(),
            bus);
    private final ToolContext context = new ToolContext(ExtractUtils.toolContext("req-1", USER));
    private final Field field = Field.builder().id(3L).identification("Talhão 1").build();

    private static PlantingWindowSummary available() {
        PlantingWindowSummary.Cycle cycle = new PlantingWindowSummary.Cycle(21, "Grupo II", List.of(
                new PlantingWindowSummary.Period(MonthDay.of(9, 21), MonthDay.of(10, 10), 20),
                new PlantingWindowSummary.Period(MonthDay.of(10, 11), MonthDay.of(10, 20), 30)));
        PlantingWindowSummary.Crop crop = new PlantingWindowSummary.Crop("Soja", "2026/2027", "Portaria SPA 123",
                "AD3", 1, true, List.of(cycle));
        return new PlantingWindowSummary(PlantingWindowStatus.AVAILABLE, "Soja", "Rio Verde/GO", "LAB_REPORT",
                "SEQUEIRO", List.of(crop));
    }

    @Test
    void getPlantingWindow_isReadOnlyAndAnswersStraightToTheUser() throws Exception {
        Tool tool = PlantingWindowTools.class.getMethod("getPlantingWindow", String.class, ToolContext.class)
                .getAnnotation(Tool.class);

        assertThat(tool.returnDirect()).isTrue();
    }

    @Test
    void getPlantingWindow_showsEveryPeriodWithItsRisk_readingWithTheUserFromTheContext() {
        when(resolver.resolve(USER, "Talhão 1")).thenReturn(new FieldNameResolver.Resolution(field, null));
        when(reader.summarize(3L, USER)).thenReturn(available());

        String answer = tools.getPlantingWindow("Talhão 1", context);

        assertThat(answer).contains("Janela de plantio do ZARC", "Talhão 1", "Rio Verde/GO", "Soja", "Grupo II",
                "| 21/09 a 10/10 | 20% |", "| 11/10 a 20/10 | 30% |", "NM1", "calculado do laudo");
        verify(reader).summarize(3L, USER);
    }

    @Test
    void getPlantingWindow_withoutData_saysWhatIsMissing() {
        when(resolver.resolve(USER, "Talhão 1")).thenReturn(new FieldNameResolver.Resolution(field, null));
        when(reader.summarize(3L, USER)).thenReturn(new PlantingWindowSummary(PlantingWindowStatus.CROP_NOT_SET, null,
                null, null, null, List.of()));

        String answer = tools.getPlantingWindow("Talhão 1", context);

        assertThat(answer).contains("não tem cultura informada");
    }

    @Test
    void getPlantingWindow_fieldNotFound_offersButtons_andReadsNothing() {
        when(resolver.resolve(USER, "Talhão 9")).thenReturn(new FieldNameResolver.Resolution(null,
                "Talhão 'Talhão 9' não encontrado para este usuário.", List.of("Talhão 1")));

        String answer = tools.getPlantingWindow("Talhão 9", context);

        assertThat(answer).contains("Qual talhão");
        assertThat(events).anyMatch(event -> event.contains("\"event\":\"choices\""));
        verify(reader, never()).summarize(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void getPlantingWindow_anotherUsersField_answersASafeSentence() {
        when(resolver.resolve(USER, "Talhão 1")).thenReturn(new FieldNameResolver.Resolution(field, null));
        when(reader.summarize(3L, USER)).thenThrow(new FieldNotFoundException(FieldErrorCode.FIELD_NOT_FOUND,
                "Talhão não encontrado", 3L));

        String answer = tools.getPlantingWindow("Talhão 1", context);

        assertThat(answer).contains("Talhão não encontrado").doesNotContain("Exception");
    }
}
