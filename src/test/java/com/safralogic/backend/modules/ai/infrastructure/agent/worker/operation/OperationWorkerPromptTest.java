package com.safralogic.backend.modules.ai.infrastructure.agent.worker.operation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.springframework.ai.tool.annotation.Tool;

import com.safralogic.backend.modules.ai.infrastructure.agent.tools.alert.AlertTools;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation.OperationCompletionTools;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation.OperationCostLookupTools;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation.OperationCostTools;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation.OperationTools;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.weather.WeatherTools;

/** O especialista só usa bem uma ferramenta que o prompt dele cita: ferramenta nova sem instrução reprova aqui. */
class OperationWorkerPromptTest {

    @Test
    void prompt_mentionsEveryToolOfTheOperationAgent() {
        List<String> tools = Stream.of(OperationTools.class, OperationCompletionTools.class, OperationCostTools.class, OperationCostLookupTools.class, WeatherTools.class,
                AlertTools.class)
                .flatMap(type -> Arrays.stream(type.getDeclaredMethods()))
                .filter(method -> method.isAnnotationPresent(Tool.class))
                .map(method -> method.getName())
                .toList();

        assertThat(tools).hasSize(12);
        assertThat(tools).allSatisfy(name -> assertThat(OperationWorker.SYSTEM_PROMPT).contains(name));
    }

    @Test
    void prompt_requiresTheReportFromTheUser_andForbidsComputingTheCost() {
        assertThat(OperationWorker.SYSTEM_PROMPT).contains("NEVER invent the report")
                .contains("NEVER estimate, sum or compute a cost");
    }

    @Test
    void prompt_agenda_showsOverdueFirstMarkedAndInvitesToRescheduleByRealFieldName() {
        assertThat(OperationWorker.SYSTEM_PROMPT).contains("\"atrasada\": true")
                .contains("Show the overdue ones (atrasada = true) FIRST")
                .contains("reschedule them by the REAL field name");
    }

    /** Sem o talhão, a ferramenta mostra os talhões em botões: o especialista nunca pergunta em texto. */
    @Test
    void prompt_withoutTheField_callsTheToolForTheButtons_neverAsksInText() {
        assertThat(OperationWorker.SYSTEM_PROMPT)
                .contains("call the tool WITHOUT the field name: it shows the user's fields as buttons")
                .contains("NEVER ask in text which field")
                .contains("searchPendingOperationsByField(fieldName) FIRST (without fieldName if the user did not say the field)");
    }

    /** Várias pendentes: a ferramenta já mostra os botões; repetir as opções em texto duplica a escolha na tela. */
    @Test
    void prompt_severalPending_asksWhichOneWithoutListingTheButtonsAgain() {
        assertThat(OperationWorker.SYSTEM_PROMPT)
                .contains("they are already shown as buttons: ask which one in ONE short sentence, without listing them again")
                .doesNotContain("Encontrei um plantio no dia 10 e outro no dia 15");
    }
}
