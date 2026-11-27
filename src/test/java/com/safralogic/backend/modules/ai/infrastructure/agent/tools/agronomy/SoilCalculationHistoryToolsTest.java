package com.safralogic.backend.modules.ai.infrastructure.agent.tools.agronomy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;

import com.safralogic.backend.modules.agrocalculator.application.facade.SoilCalculationHistoryReader;
import com.safralogic.backend.modules.agrocalculator.domain.dto.SoilCalculationHistoryItem;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation.FieldNameResolver;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.soilcalculation.SoilCalculationFormatter;
import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.enums.FieldErrorCode;

/** O histórico de cálculos pelo chat: o dono vem do servidor, só leitura e o texto vai direto à pessoa. */
class SoilCalculationHistoryToolsTest {

    private static final String USER = "kc-dono";

    private final List<String> events = new ArrayList<>();
    private final ToolCallEventBus bus = new ToolCallEventBus() {
        @Override
        public void emit(String requestId, String eventJson) {
            events.add(eventJson);
        }
    };
    private final FieldNameResolver resolver = mock(FieldNameResolver.class);
    private final SoilCalculationHistoryReader reader = mock(SoilCalculationHistoryReader.class);
    private final SoilCalculationHistoryTools tools = new SoilCalculationHistoryTools(resolver, reader,
            new SoilCalculationFormatter(), bus);
    private final ToolContext context = new ToolContext(ExtractUtils.toolContext("req-1", USER));
    private final Field field = Field.builder().id(3L).identification("Talhão 1").build();

    private static SoilCalculationHistoryItem item() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("limeTonsPerHectare", 2.5);
        result.put("nested", Map.of("a", 1));
        return new SoilCalculationHistoryItem("Calagem por saturação por bases", "NC = (V2 - V1) x T / PRNT",
                "Boletim 100", "laudo.pdf, camada de 0 a 20 cm", false, result, LocalDateTime.of(2026, 11, 20, 9, 30));
    }

    @Test
    void listSoilCalculationHistory_isReadOnlyAndAnswersStraightToTheUser() throws Exception {
        Tool tool = SoilCalculationHistoryTools.class
                .getMethod("listSoilCalculationHistory", String.class, ToolContext.class).getAnnotation(Tool.class);

        assertThat(tool.returnDirect()).isTrue();
    }

    @Test
    void history_showsMethodDateOriginAndResult_readingWithTheUserFromTheContext() {
        when(resolver.resolve(USER, "Talhão 1")).thenReturn(new FieldNameResolver.Resolution(field, null));
        when(reader.recentHistory(3L, USER, SoilCalculationHistoryTools.HISTORY_SHOWN)).thenReturn(List.of(item()));

        String answer = tools.listSoilCalculationHistory("Talhão 1", context);

        assertThat(answer).contains("Histórico de cálculos", "Talhão 1", "Calagem por saturação por bases",
                "20/11/2026 09:30", "laudo.pdf", "Boletim 100", "limeTonsPerHectare 2\\.5").doesNotContain("nested");
        verify(reader).recentHistory(3L, USER, SoilCalculationHistoryTools.HISTORY_SHOWN);
    }

    @Test
    void history_empty_saysThereIsNothingYet() {
        when(resolver.resolve(USER, "Talhão 1")).thenReturn(new FieldNameResolver.Resolution(field, null));
        when(reader.recentHistory(3L, USER, SoilCalculationHistoryTools.HISTORY_SHOWN)).thenReturn(List.of());

        assertThat(tools.listSoilCalculationHistory("Talhão 1", context)).contains("ainda não tem cálculo");
    }

    @Test
    void history_fieldNotFound_offersButtons_andReadsNothing() {
        when(resolver.resolve(USER, "Talhão 9")).thenReturn(new FieldNameResolver.Resolution(null,
                "Talhão 'Talhão 9' não encontrado para este usuário.", List.of("Talhão 1")));

        String answer = tools.listSoilCalculationHistory("Talhão 9", context);

        assertThat(answer).contains("Qual talhão");
        assertThat(events).anyMatch(event -> event.contains("\"event\":\"choices\""));
        verify(reader, never()).recentHistory(any(), any(), anyInt());
    }

    @Test
    void history_anotherUsersField_answersASafeSentence() {
        when(resolver.resolve(USER, "Talhão 1")).thenReturn(new FieldNameResolver.Resolution(field, null));
        when(reader.recentHistory(3L, USER, SoilCalculationHistoryTools.HISTORY_SHOWN))
                .thenThrow(new FieldNotFoundException(FieldErrorCode.FIELD_NOT_FOUND, "Talhão não encontrado", 3L));

        String answer = tools.listSoilCalculationHistory("Talhão 1", context);

        assertThat(answer).contains("Talhão não encontrado").doesNotContain("Exception");
    }
}
