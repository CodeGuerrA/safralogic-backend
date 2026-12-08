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
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;

import com.safralogic.backend.modules.agrocalculator.application.facade.SoilCalculationHistoryReader;
import com.safralogic.backend.modules.agrocalculator.domain.dto.SoilCalculationHistoryItem;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation.FieldNameResolver;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.soilcalculation.CalculationHistoryFormatter;
import com.safralogic.backend.modules.farm.application.facade.FarmReader;
import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.application.facade.FieldLister;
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
            new CalculationHistoryFormatter(), bus);
    private final ToolContext context = new ToolContext(ExtractUtils.toolContext("req-1", USER));
    private final Field field = Field.builder().id(3L).identification("Talhão 1").build();

    private static SoilCalculationHistoryItem item() {
        List<SoilCalculationHistoryItem.ResultValue> result = List
                .of(new SoilCalculationHistoryItem.ResultValue("Dose de calcário a aplicar", "2,5", "t/ha"));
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
                "20/11/2026 09:30", "laudo.pdf", "Boletim 100", "Dose de calcário a aplicar: 2,5 t/ha").doesNotContain("limeTonsPerHectare");
        verify(reader).recentHistory(3L, USER, SoilCalculationHistoryTools.HISTORY_SHOWN);
    }

    @Test
    void history_empty_saysThereIsNothingYet() {
        when(resolver.resolve(USER, "Talhão 1")).thenReturn(new FieldNameResolver.Resolution(field, null));
        when(reader.recentHistory(3L, USER, SoilCalculationHistoryTools.HISTORY_SHOWN)).thenReturn(List.of());

        assertThat(tools.listSoilCalculationHistory("Talhão 1", context)).contains("ainda não tem cálculos salvos");
    }

    /**
     * O laço que o Carlos viu: o talhão existe, sem nenhum cálculo, e o nome chega com ou sem acento (o modelo
     * corrige "Talhao" para "Talhão"). Com o resolvedor de verdade, a resposta é a frase do vazio, com o próximo
     * passo, e nunca os botões de escolha de novo.
     */
    @Test
    void history_existingFieldWithoutCalculations_answersTheEmptySentence_neverTheChoicesAgain() {
        FieldLister fieldLister = mock(FieldLister.class);
        FarmReader farmReader = mock(FarmReader.class);
        Field guerra = Field.builder().id(7L).farmId(1L).identification("Talhao Guerra").build();
        when(fieldLister.listFields(USER)).thenReturn(List.of(guerra,
                Field.builder().id(8L).farmId(1L).identification("Talhão Sede").build()));
        when(reader.recentHistory(7L, USER, SoilCalculationHistoryTools.HISTORY_SHOWN)).thenReturn(List.of());
        SoilCalculationHistoryTools real = new SoilCalculationHistoryTools(new FieldNameResolver(fieldLister, farmReader),
                reader, new CalculationHistoryFormatter(), bus);

        for (String typed : List.of("Talhao Guerra", "Talhão Guerra", "talhão guerra")) {
            String answer = real.listSoilCalculationHistory(typed, context);

            assertThat(answer).as(typed).contains("O talhão Talhao Guerra ainda não tem cálculos salvos")
                    .contains("Quanto de calcário").doesNotContain("Qual talhão");
        }
        assertThat(events).noneMatch(event -> event.contains("\"event\":\"choices\""));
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
