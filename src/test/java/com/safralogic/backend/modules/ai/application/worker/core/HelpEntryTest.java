package com.safralogic.backend.modules.ai.application.worker.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.ai.application.worker.enums.RouteDecision;

/** A entrada da ajuda é o que a pessoa lê na apresentação do assistente: sem campo em branco e sem ferramenta solta. */
class HelpEntryTest {

    private static final List<String> TOOLS = List.of("FarmTools.getFarms");

    @Test
    void new_withEveryField_keepsThem() {
        HelpEntry entry = new HelpEntry("Fazendas", "Cadastrar e listar fazendas", "Liste minhas fazendas", TOOLS);

        assertThat(entry.block()).isEqualTo("Fazendas");
        assertThat(entry.does()).isEqualTo("Cadastrar e listar fazendas");
        assertThat(entry.example()).isEqualTo("Liste minhas fazendas");
        assertThat(entry.tools()).containsExactly("FarmTools.getFarms");
    }

    @Test
    void new_blankBlockDoesOrExample_failsNamingTheField() {
        assertThatThrownBy(() -> new HelpEntry(" ", "faz", "peça", TOOLS)).hasMessageContaining("bloco");
        assertThatThrownBy(() -> new HelpEntry("Área", "", "peça", TOOLS)).hasMessageContaining("o que faz");
        assertThatThrownBy(() -> new HelpEntry("Área", "faz", null, TOOLS)).hasMessageContaining("exemplo");
    }

    @Test
    void new_withoutTools_fails() {
        assertThatThrownBy(() -> new HelpEntry("Área", "faz", "peça", List.of())).hasMessageContaining("ferramenta");
        assertThatThrownBy(() -> new HelpEntry("Área", "faz", "peça", null)).hasMessageContaining("ferramenta");
    }

    @Test
    void new_textWithTheTableSeparator_fails() {
        assertThatThrownBy(() -> new HelpEntry("Área", "a | b", "peça", TOOLS)).hasMessageContaining("|");
    }

    @Test
    void tools_listChangedAfterwards_doesNotChangeTheEntry() {
        List<String> tools = new ArrayList<>(TOOLS);
        HelpEntry entry = new HelpEntry("Área", "faz", "peça", tools);

        tools.add("Outra.ferramenta");

        assertThat(entry.tools()).isEqualTo(TOOLS);
    }

    @Test
    void routeGuide_withoutHelp_hasAnEmptyHelpList() {
        RouteGuide guide = new RouteGuide(RouteDecision.FARM, "- FARM: x", true, List.of());

        assertThat(guide.help()).isEmpty();
    }

    @Test
    void routeGuide_withHelp_carriesTheEntriesInOrder() {
        HelpEntry first = new HelpEntry("A", "faz a", "peça a", TOOLS);
        HelpEntry second = new HelpEntry("B", "faz b", "peça b", List.of("FarmTools.createFarm"));

        RouteGuide guide = new RouteGuide(RouteDecision.FARM, "- FARM: x", true, List.of(), List.of(first, second));

        assertThat(guide.help()).containsExactly(first, second);
    }
}
