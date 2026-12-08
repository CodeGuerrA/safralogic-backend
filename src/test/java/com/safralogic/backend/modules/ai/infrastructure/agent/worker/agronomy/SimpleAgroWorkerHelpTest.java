package com.safralogic.backend.modules.ai.infrastructure.agent.worker.agronomy;

import static com.safralogic.backend.modules.ai.infrastructure.agent.config.RouterPromptFixtures.productionGuides;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Comparator;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.ai.application.worker.core.HelpEntry;
import com.safralogic.backend.modules.ai.application.worker.core.NotDoneHere;
import com.safralogic.backend.modules.ai.application.worker.core.OutOfScope;
import com.safralogic.backend.modules.ai.application.worker.core.RouteGuide;
import com.safralogic.backend.modules.ai.application.worker.enums.RouteDecision;

/**
 * "O que você faz?" responde com o que cada especialista declara de verdade no próprio guia de rota: especialista
 * ou ferramenta nova entra na apresentação sem tocar no texto do assistente geral (a cobertura de ferramentas sem
 * entrada reprova em {@code HelpCoverageTest}).
 */
class SimpleAgroWorkerHelpTest {

    private static List<HelpEntry> entriesInRouteOrder() {
        return productionGuides().stream()
                .sorted(Comparator.comparing(RouteGuide::route))
                .flatMap(guide -> guide.help().stream())
                .toList();
    }

    private static String helpTableOf(String prompt) {
        return String.join("\n", prompt.lines().map(String::strip).filter(line -> line.startsWith("|")).toList());
    }

    @Test
    void systemPrompt_everyEntry_becomesOneTableRowWithItsExampleInQuotes() {
        String table = helpTableOf(SimpleAgroWorker.systemPrompt(productionGuides()));

        for (HelpEntry entry : entriesInRouteOrder()) {
            assertThat(table).contains("| " + entry.block() + " | " + entry.does() + " | \"" + entry.example() + "\" |");
        }
    }

    @Test
    void systemPrompt_rows_followTheOrderOfTheRoutes() {
        List<String> rows = helpTableOf(SimpleAgroWorker.systemPrompt(productionGuides())).lines()
                .filter(line -> !line.startsWith("| Área") && !line.startsWith("|---")).toList();

        assertThat(rows).hasSameSizeAs(entriesInRouteOrder());
        for (int index = 0; index < rows.size(); index++) {
            assertThat(rows.get(index)).startsWith("| " + entriesInRouteOrder().get(index).block() + " |");
        }
    }

    @Test
    void systemPrompt_guidesInAnyOrder_giveTheSameTable() {
        List<RouteGuide> reversed = productionGuides().reversed();

        assertThat(SimpleAgroWorker.systemPrompt(reversed)).isEqualTo(SimpleAgroWorker.systemPrompt(productionGuides()));
    }

    @Test
    void systemPrompt_theOldHandWrittenTexts_areGone() {
        String prompt = SimpleAgroWorker.systemPrompt(productionGuides());

        assertThat(prompt).doesNotContain("Sim. Faço estes cálculos", "{helpTable}");
    }

    @Test
    void systemPrompt_soilCalculations_showUpAsTheirOwnRows() {
        String table = helpTableOf(SimpleAgroWorker.systemPrompt(productionGuides()));

        assertThat(productionGuides()).filteredOn(guide -> guide.route() == RouteDecision.SOIL_CALCULATION)
                .singleElement().satisfies(guide -> assertThat(guide.help()).hasSize(7));
        assertThat(table).contains("| Interpretação do solo |", "| Adubação |", "| Calagem |", "| Gessagem |",
                "| Data de plantio |", "| Janela de plantio |", "| Histórico de cálculos |");
    }

    @Test
    void systemPrompt_withoutGuides_hasNoRowsAndKeepsTheHeader() {
        String table = helpTableOf(SimpleAgroWorker.systemPrompt(List.of()));

        assertThat(table.lines()).hasSize(2);
    }

    @Test
    void systemPrompt_helpAnswer_closesWithTheCatalogOfWhatTheChatDoesNot() {
        String prompt = SimpleAgroWorker.systemPrompt(productionGuides());

        assertThat(prompt).contains("### O que ainda não faço no chat")
                .contains(NotDoneHere.asList())
                .doesNotContain("com a tela e o caminho");
        assertThat(prompt.indexOf(NotDoneHere.asList())).isGreaterThan(prompt.indexOf("> **Dica:**"));
    }

    @Test
    void systemPrompt_aRequestWithoutATool_followsTheRuleOfTheOutOfScope() {
        assertThat(SimpleAgroWorker.systemPrompt(productionGuides())).contains(OutOfScope.noToolGuidance());
    }
}
