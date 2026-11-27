package com.safralogic.backend.modules.ai.infrastructure.agent.config;

import static com.safralogic.backend.modules.ai.infrastructure.agent.config.RouterPromptFixtures.productionGuides;
import static com.safralogic.backend.modules.ai.infrastructure.agent.config.RouterPromptFixtures.routerSystemPrompt;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import com.safralogic.backend.modules.ai.application.worker.core.RouteGuide;
import com.safralogic.backend.modules.ai.application.worker.enums.RouteDecision;

/**
 * O prompt do roteador montado pelos guias de cada rota tem de sair idêntico ao texto de referência
 * ({@code ai/router-system-prompt.txt}, gravado do prompt que o {@code AiConfig} montava na mão). Nenhuma chamada
 * paga: o modelo é falso.
 */
class RouterSystemPromptTest {

    private static String reference() {
        try {
            return new ClassPathResource("ai/router-system-prompt.txt").getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static List<RouteGuide> guidesReplacing(RouteDecision route, RouteGuide replacement) {
        List<RouteGuide> guides = new ArrayList<>(productionGuides());
        guides.removeIf(guide -> guide.route() == route);
        guides.add(replacement);
        return guides;
    }

    private static RouteGuide guideOf(RouteDecision route) {
        return productionGuides().stream().filter(guide -> guide.route() == route).findFirst().orElseThrow();
    }

    @Test
    void routerSystemPrompt_guidesOfTheRealConfigurations_isIdenticalToTheReferenceText() {
        assertThat(routerSystemPrompt(productionGuides())).isEqualTo(reference());
    }

    @Test
    void routerSystemPrompt_guidesInAnyOrder_isIdenticalToTheReferenceText() {
        List<RouteGuide> shuffled = new ArrayList<>(productionGuides());
        Collections.reverse(shuffled);

        assertThat(routerSystemPrompt(shuffled)).isEqualTo(reference());
    }

    @Test
    void productionGuides_realConfigurations_coverEveryRoute() {
        assertThat(productionGuides()).extracting(RouteGuide::route)
                .containsExactlyInAnyOrder(RouteDecision.values());
    }

    @Test
    void routerSystemPrompt_aNewSpecialistGuide_entersTheCategoriesTheFlowsAndTheExamplesWithoutEditingTheTemplate() {
        List<RouteGuide> withNew = guidesReplacing(RouteDecision.SOIL_CALCULATION, new RouteGuide(
                RouteDecision.SOIL_CALCULATION, "- SOIL_CALCULATION: algo novo", true,
                List.of("Current Flow X + \"nova frase\" -> SOIL_CALCULATION")));

        String prompt = routerSystemPrompt(withNew);

        assertThat(prompt).contains("    - SOIL_CALCULATION: algo novo\n    - INVENTORY:");
        assertThat(prompt).contains("or SOIL_CALCULATION_ACTIVE, or INVENTORY_ACTIVE:");
        assertThat(prompt).contains("Current Flow X + \"nova frase\" -> SOIL_CALCULATION;");
    }

    @Test
    void routerSystemPrompt_oneGuideLess_failsNamingTheMissingRoute() {
        List<RouteGuide> withoutCalculation = new ArrayList<>(productionGuides());
        withoutCalculation.removeIf(guide -> guide.route() == RouteDecision.SOIL_CALCULATION);

        assertThatThrownBy(() -> routerSystemPrompt(withoutCalculation))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Faltam: [SOIL_CALCULATION]");
    }

    @Test
    void routerSystemPrompt_theSameRouteTwice_failsNamingTheRepeatedRoute() {
        List<RouteGuide> twice = new ArrayList<>(productionGuides());
        twice.add(guideOf(RouteDecision.PRODUCER));

        assertThatThrownBy(() -> routerSystemPrompt(twice))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Repetidas: [PRODUCER]");
    }

    @Test
    void routerSystemPrompt_noGuideBringsExamples_leavesNoLoneDotAfterTheExamplesLine() {
        List<RouteGuide> withoutExamples = productionGuides().stream()
                .map(guide -> new RouteGuide(guide.route(), guide.text(), guide.keepsFlow(), List.of()))
                .toList();

        String prompt = routerSystemPrompt(withoutExamples);

        assertThat(prompt.lines().map(String::strip)).doesNotContain(".");
        assertThat(prompt).doesNotContain("Current Flow VISIT_ACTIVE +");
    }

    @Test
    void routerSystemPrompt_nonCollectionFlows_startWithTheGeneralRouteThenTheOthersInRouteOrder() {
        // A rota de consulta que deixa de seguir a conversa não passa à frente da rota geral por isso.
        RouteGuide season = guideOf(RouteDecision.SEASON_RESULT);
        List<RouteGuide> guides = guidesReplacing(RouteDecision.SEASON_RESULT,
                new RouteGuide(season.route(), season.text(), false, season.switchExamples()));

        String prompt = routerSystemPrompt(guides);

        assertThat(prompt).contains("(NONE, SIMPLE_AGRO_ACTIVE, SEASON_ACTIVE, SOIL_CALCULATION_ACTIVE, INVENTORY_ACTIVE)");
        assertThat(prompt).doesNotContain("or SEASON_ACTIVE");
    }

    @Test
    void routeGuide_blankText_isRefused() {
        assertThatThrownBy(() -> new RouteGuide(RouteDecision.FARM, " ", true, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    /**
     * No repasse, o especialista excluído já respondeu a parte que era dele: o classificador escolhe pela parte que
     * sobrou. Sem isso, "minhas fazendas e os meus talhões" com FARM excluído foi para PRODUCER (log de 27/11, 13:05).
     */
    @Test
    void routerSystemPrompt_excludedCategory_choosesByThePartThatIsLeft() {
        String prompt = routerSystemPrompt(productionGuides());

        assertThat(prompt)
                .contains("the parts of the message that are its own and passed on the rest")
                .contains("pick the category of the part that is LEFT")
                .contains("\"minhas fazendas e os meus talhões\" -> FIELD");
    }
}
