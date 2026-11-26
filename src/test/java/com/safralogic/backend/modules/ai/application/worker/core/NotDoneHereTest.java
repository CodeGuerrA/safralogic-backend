package com.safralogic.backend.modules.ai.application.worker.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;

/** O catálogo do que o chat não faz: cada ação aponta a tela e o caminho do portal onde a pessoa a faz. */
class NotDoneHereTest {

    @Test
    void items_everyOne_hasActionScreenAndAnAbsolutePath() {
        assertThat(NotDoneHere.items()).isNotEmpty().allSatisfy(item -> {
            assertThat(item.action()).isNotBlank();
            assertThat(item.screen()).isNotBlank();
            assertThat(item.path()).startsWith("/");
        });
    }

    @Test
    void items_noActionIsRepeated() {
        assertThat(NotDoneHere.items()).extracting(NotDoneHere.Item::action).doesNotHaveDuplicates();
    }

    @Test
    void items_coverTheThingsThePortalDoesAndTheChatDoesNot() {
        List<String> actions = NotDoneHere.items().stream().map(NotDoneHere.Item::action).toList();

        assertThat(String.join(" | ", actions)).contains("Excluir", "safra", "colheita", "relatório", "estoque",
                "laudo", "mapa");
    }

    @Test
    void items_theFrontPaths_areTheRealRoutesOfThePortal() {
        // As rotas conferidas em safralogic-frontend/src/App.tsx (linhas 133-157).
        List<String> portalRoutes = List.of("/dashboard", "/produtores", "/fazendas", "/talhoes", "/estoque",
                "/biblioteca", "/relatorios", "/perfil", "/alertas");

        assertThat(NotDoneHere.items()).extracting(NotDoneHere.Item::path)
                .allSatisfy(path -> assertThat(portalRoutes.stream().anyMatch(route -> path.equals(route)
                        || path.startsWith(route + "/"))).as("rota do portal: %s", path).isTrue());
    }

    @Test
    void asList_oneLinePerItem_withTheActionTheScreenAndThePath() {
        String list = NotDoneHere.asList();

        assertThat(list.lines()).hasSameSizeAs(NotDoneHere.items());
        for (NotDoneHere.Item item : NotDoneHere.items()) {
            assertThat(list).contains("- **" + item.action() + ":** " + item.screen() + " (`" + item.path() + "`)");
        }
    }

    @Test
    void item_blankField_failsNamingIt() {
        assertThatThrownBy(() -> new NotDoneHere.Item(" ", "Tela", "/x")).hasMessageContaining("ação");
        assertThatThrownBy(() -> new NotDoneHere.Item("Faz", "", "/x")).hasMessageContaining("tela");
        assertThatThrownBy(() -> new NotDoneHere.Item("Faz", "Tela", "x")).hasMessageContaining("caminho");
    }
}
