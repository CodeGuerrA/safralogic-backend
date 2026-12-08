package com.safralogic.backend.modules.ai.application.worker.core;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** O pedido sem ferramenta aponta a tela do catálogo, sem virar consulta à base da Embrapa. */
class OutOfScopeTest {

    @Test
    void noToolGuidance_listsEveryActionOfTheCatalogWithItsScreen() {
        String guidance = OutOfScope.noToolGuidance();

        assertThat(guidance).contains(NotDoneHere.asList());
    }

    /** "acesse a tela de Estoque (`/estoque`)": a regra pedia o caminho entre crases, e o modelo obedecia. */
    @Test
    void bothRules_nameTheScreen_andNeverAskForTheRoute() {
        assertThat(OutOfScope.RULE).doesNotContain("backticks").doesNotContain("path");
        assertThat(OutOfScope.noToolGuidance()).doesNotContain("crases").doesNotContain("caminho");
    }

    @Test
    void noToolGuidance_forbidsTheEmbrapaToolsForAnActionRequest() {
        String guidance = OutOfScope.noToolGuidance();

        assertThat(guidance).contains("consultarEspecialistaManejo", "consultarLegislacaoAgrofit")
                .contains("NÃO chame");
    }

    @Test
    void noToolGuidance_saysWhereToDoItInPlainWords_withoutExclamation() {
        String guidance = OutOfScope.noToolGuidance();

        assertThat(guidance).contains("Isso eu não faço pelo chat").doesNotContain("!");
    }

    @Test
    void rule_forTheToolSpecialists_stillHandsTheRequestToTheServer() {
        assertThat(OutOfScope.RULE).contains(OutOfScope.MARKER).contains("The server hands the request");
    }
}
