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
    /** O talhão existe e o ciclo não tem laudo: a frase do vazio com o próximo passo, nunca os botões de novo. */
    @Test
    void listSoilAnalysesByField_existingFieldWithoutReports_saysSoWithTheNextStep_withoutButtons() {
        com.safralogic.backend.modules.field.domain.entity.Field guerra = com.safralogic.backend.modules.field.domain.entity.Field
                .builder().id(7L).identification("Talhao Guerra").build();
        when(resolver.resolve(USER, "Talhão Guerra")).thenReturn(new FieldNameResolver.Resolution(guerra, null));
        com.safralogic.backend.modules.cycle.domain.entity.Cycle cycle = com.safralogic.backend.modules.cycle.domain.entity.Cycle
                .builder().id(3L).name("Safra 25/26").build();
        when(cycles.findActiveCycle(7L, USER)).thenReturn(java.util.Optional.of(cycle));
        when(facade.listByCycle(org.mockito.ArgumentMatchers.eq(3L), org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.eq(USER))).thenReturn(org.springframework.data.domain.Page.empty());

        String reply = tools.listSoilAnalysesByField("Talhão Guerra", context);

        assertThat(reply).isEqualTo("O talhão Talhao Guerra ainda não tem análise de solo na safra Safra 25/26. "
                + "Para cadastrar, envie o laudo pelo talhão.");
        assertThat(events).noneMatch(event -> event.contains("\"choices\""));
    }

    /** Sem safra em andamento não há onde procurar o laudo: a frase diz isso e o que fazer. */
    @Test
    void listSoilAnalysesByField_fieldWithoutActiveSeason_saysSoWithTheNextStep() {
        com.safralogic.backend.modules.field.domain.entity.Field guerra = com.safralogic.backend.modules.field.domain.entity.Field
                .builder().id(7L).identification("Talhao Guerra").build();
        when(resolver.resolve(USER, "Talhao Guerra")).thenReturn(new FieldNameResolver.Resolution(guerra, null));
        when(cycles.findActiveCycle(7L, USER)).thenReturn(java.util.Optional.empty());

        assertThat(tools.listSoilAnalysesByField("Talhao Guerra", context))
                .isEqualTo("O talhão Talhao Guerra não tem safra em andamento, e o laudo de solo fica na safra. "
                        + "Para começar uma, peça: \"Inicie a safra do talhão Talhao Guerra\".");
    }
    /**
     * "Me mostre os laudos": a lista sai também como o quadro de botões, cada um com o pedido inteiro. Dois laudos de
     * mesmo nome se distinguem pela data e hora do envio, no rótulo e no pedido.
     */
    @Test
    void listSoilAnalysesByField_offersEachReportAsAButton_withTheWholeRequest_andTheTimeTellsSameNamesApart() {
        com.safralogic.backend.modules.field.domain.entity.Field field = com.safralogic.backend.modules.field.domain.entity.Field
                .builder().id(7L).identification("Talhão 01").build();
        when(resolver.resolve(USER, "Talhão 01")).thenReturn(new FieldNameResolver.Resolution(field, null));
        when(resolver.labelOf(USER, field)).thenReturn("Talhão 01");
        com.safralogic.backend.modules.cycle.domain.entity.Cycle cycle = com.safralogic.backend.modules.cycle.domain.entity.Cycle
                .builder().id(3L).name("Safra 25/26").build();
        when(cycles.findActiveCycle(7L, USER)).thenReturn(java.util.Optional.of(cycle));
        when(facade.listByCycle(org.mockito.ArgumentMatchers.eq(3L), org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.eq(USER))).thenReturn(new org.springframework.data.domain.PageImpl<>(List.of(
                        com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis.builder().id(14L)
                                .fileName("laudo-cerrado.pdf").createdAt(java.time.LocalDateTime.of(2026, 8, 27, 10, 9)).build(),
                        com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis.builder().id(15L)
                                .fileName("laudo-cerrado.pdf").createdAt(java.time.LocalDateTime.of(2026, 8, 27, 11, 30)).build())));

        tools.listSoilAnalysesByField("Talhão 01", context);

        assertThat(events).anyMatch(event -> event.contains("\"event\":\"choices\"")
                && event.contains("\"label\":\"laudo-cerrado.pdf\"")
                && event.contains("\"detail\":\"Enviado em 27/08/2026 às 10:09\"")
                && event.contains("\"value\":\"Extrair a análise \\\"laudo-cerrado.pdf, enviado em 27/08/2026 às 11:30\\\" do \\\"Talhão 01\\\"\""));
    }

    /**
     * 07/12: dois laudos de mesmo nome enviados no mesmo minuto davam dois botões idênticos, e o clique no 2º virou a
     * pergunta "1ª ou 2ª?" em texto. Só nesse caso, o botão leva também a posição na tabela (a coluna #).
     */
    @Test
    void listSoilAnalysesByField_sameNameAndSameMinute_theButtonsCarryThePositionInTheTable() {
        com.safralogic.backend.modules.field.domain.entity.Field field = com.safralogic.backend.modules.field.domain.entity.Field
                .builder().id(7L).identification("Talhão 01").build();
        when(resolver.resolve(USER, "Talhão 01")).thenReturn(new FieldNameResolver.Resolution(field, null));
        when(resolver.labelOf(USER, field)).thenReturn("Talhão 01");
        com.safralogic.backend.modules.cycle.domain.entity.Cycle cycle = com.safralogic.backend.modules.cycle.domain.entity.Cycle
                .builder().id(3L).name("Safra 25/26").build();
        when(cycles.findActiveCycle(7L, USER)).thenReturn(java.util.Optional.of(cycle));
        java.time.LocalDateTime sameMinute = java.time.LocalDateTime.of(2026, 12, 7, 22, 40);
        when(facade.listByCycle(org.mockito.ArgumentMatchers.eq(3L), org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.eq(USER))).thenReturn(new org.springframework.data.domain.PageImpl<>(List.of(
                        com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis.builder().id(14L)
                                .fileName("laudo.pdf").createdAt(sameMinute.plusSeconds(5)).build(),
                        com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis.builder().id(15L)
                                .fileName("laudo.pdf").createdAt(sameMinute.plusSeconds(40)).build())));

        tools.listSoilAnalysesByField("Talhão 01", context);

        assertThat(events).anyMatch(event -> event.contains("\"event\":\"choices\"")
                && event.contains("\"detail\":\"Enviado em 07/12/2026 às 22:40, nº 1 da lista\"")
                && event.contains("\"detail\":\"Enviado em 07/12/2026 às 22:40, nº 2 da lista\"")
                && event.contains("\"value\":\"Extrair a análise \\\"laudo.pdf, enviado em 07/12/2026 às 22:40, nº 2 da lista\\\" do \\\"Talhão 01\\\"\""));
    }
}
