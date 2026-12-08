package com.safralogic.backend.modules.ai.application.worker.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * O catálogo do que o chat não faz: cada ação aponta a tela pelo nome que a pessoa vê no menu, nunca pela rota. A rota
 * ("/estoque") aparecia crua na resposta, em código cinza no portal e em texto solto no app (08/12/2026).
 */
class NotDoneHereTest {

    @Test
    void items_everyOne_hasActionAndScreen() {
        assertThat(NotDoneHere.items()).isNotEmpty().allSatisfy(item -> {
            assertThat(item.action()).isNotBlank();
            assertThat(item.screen()).isNotBlank();
        });
    }

    @Test
    void items_noActionIsRepeated() {
        assertThat(NotDoneHere.items()).extracting(NotDoneHere.Item::action).doesNotHaveDuplicates();
    }

    @Test
    void items_coverTheThingsThePortalDoesAndTheChatDoesNot() {
        List<String> actions = NotDoneHere.items().stream().map(NotDoneHere.Item::action).toList();

        assertThat(String.join(" | ", actions)).contains("Excluir", "relatório", "estoque",
                "laudo", "mapa");
    }

    /** A tela começa pelo menu onde ela mora, para a pessoa saber aonde ir sem ver a rota. */
    @Test
    void items_theScreen_startsWithTheMenuThePersonSees() {
        List<String> menus = List.of("Agendamento", "Produtores", "Fazendas", "Talhões", "Estoque",
                "Biblioteca agrícola", "Documentação e relatórios", "Perfil", "Alertas");

        assertThat(NotDoneHere.items()).extracting(NotDoneHere.Item::screen)
                .allSatisfy(screen -> assertThat(menus.stream().anyMatch(screen::startsWith))
                        .as("tela começa pelo menu: %s", screen).isTrue());
    }

    @Test
    void asList_oneLinePerItem_withTheActionAndTheScreen_andNoRoute() {
        String list = NotDoneHere.asList();

        assertThat(list.lines()).hasSameSizeAs(NotDoneHere.items());
        for (NotDoneHere.Item item : NotDoneHere.items()) {
            assertThat(list).contains("- **" + item.action() + ":** " + item.screen());
        }
        assertThat(list).doesNotContain("`").doesNotContainPattern("(^|\\s|\\()/[a-z]");
    }

    @Test
    void item_blankField_failsNamingIt() {
        assertThatThrownBy(() -> new NotDoneHere.Item(" ", "Tela")).hasMessageContaining("ação");
        assertThatThrownBy(() -> new NotDoneHere.Item("Faz", "")).hasMessageContaining("tela");
    }
}
