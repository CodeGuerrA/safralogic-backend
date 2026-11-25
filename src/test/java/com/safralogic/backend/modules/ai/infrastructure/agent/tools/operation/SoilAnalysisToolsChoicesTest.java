package com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;

import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.core.OcrWorker;
import com.safralogic.backend.modules.cycle.application.facade.ActiveCycleLookup;
import com.safralogic.backend.modules.soilanalysis.application.facade.SoilAnalysisModuleFacade;

/** Sem o talhão, a listagem de análises mostra os talhões da pessoa em botões que levam o pedido inteiro. */
class SoilAnalysisToolsChoicesTest {

    private static final String USER = "kc-dono";

    private final List<String> events = new ArrayList<>();
    private final ToolCallEventBus bus = new ToolCallEventBus() {
        @Override
        public void emit(String requestId, String eventJson) {
            events.add(eventJson);
        }
    };
    private final FieldNameResolver resolver = mock(FieldNameResolver.class);
    private final ActiveCycleLookup cycles = mock(ActiveCycleLookup.class);
    private final SoilAnalysisModuleFacade facade = mock(SoilAnalysisModuleFacade.class);
    private final SoilAnalysisTools tools = new SoilAnalysisTools(resolver, cycles, facade, mock(OcrWorker.class),
            bus);
    private final ToolContext context = new ToolContext(ExtractUtils.toolContext("req-1", USER));

    @Test
    void listSoilAnalysesByField_blankNameWithSeveralFields_offersThemAsButtonsWithTheWholeRequest() {
        when(resolver.resolve(USER, " ")).thenReturn(new FieldNameResolver.Resolution(null,
                "Qual talhão você quer usar?", List.of("Talhão 1", "Talhão 2")));

        String reply = tools.listSoilAnalysesByField(" ", context);

        assertThat(reply).contains("botões").doesNotContain("''");
        assertThat(events).anyMatch(event -> event.contains("\"label\":\"Talhão 2\"")
                && event.contains("\"value\":\"Listar as análises de solo do \\\"Talhão 2\\\"\""));
        verifyNoInteractions(cycles, facade);
    }
}
