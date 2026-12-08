package com.safralogic.backend.modules.agrocalculator.domain.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

/** O texto do botão (título, com a posição só quando ele se repete) e o número que a pessoa digita. */
class SoilChoiceTokenTest {

    private static final List<SoilChoiceOption> OPTIONS = List.of(new SoilChoiceOption("laudo.pdf", "Lido em 27/08/2026, 10h09"),
            new SoilChoiceOption("laudo.pdf", "Lido em 27/08/2026, 10h09"), new SoilChoiceOption("outro.pdf", null));

    @Test
    void of_uniqueTitle_isTheTitleAlone() {
        assertThat(SoilChoiceToken.of(OPTIONS, 2)).isEqualTo("outro.pdf");
    }

    @Test
    void of_repeatedTitle_carriesThePlaceInTheList() {
        assertThat(SoilChoiceToken.of(OPTIONS, 0)).isEqualTo("laudo.pdf (1º da lista)");
        assertThat(SoilChoiceToken.of(OPTIONS, 1)).isEqualTo("laudo.pdf (2º da lista)");
    }

    /** Mesmo arquivo lido em horas diferentes: o desempate é a hora da leitura, que não muda de ordem. */
    @Test
    void of_repeatedTitle_withDifferentReadTimes_carriesTheReadTime_notThePlace() {
        List<SoilChoiceOption> options = List.of(new SoilChoiceOption("laudo.pdf", "Lido em 27/08/2026, 10h09"),
                new SoilChoiceOption("laudo.pdf", "Lido em 17/11/2026, 16h56"));

        assertThat(SoilChoiceToken.of(options, 0)).isEqualTo("laudo.pdf, lido em 27/08/2026, 10h09");
        assertThat(SoilChoiceToken.of(options, 1)).isEqualTo("laudo.pdf, lido em 17/11/2026, 16h56");
    }

    /** Sem acento e sem caixa: "às" e "as", "Laudo" e "laudo" são o mesmo texto. */
    @Test
    void sameTitle_ignoresAccents() {
        assertThat(SoilChoiceToken.sameTitle("Análise às 10h.pdf", "analise as 10h.pdf")).isTrue();
    }

    @Test
    void parsePlace_readsWhatOfWrites() {
        assertThat(SoilChoiceToken.parsePlace(SoilChoiceToken.of(OPTIONS, 1)))
                .contains(new SoilChoiceToken.Place("laudo.pdf", 1));
        assertThat(SoilChoiceToken.parsePlace("laudo.pdf")).isEmpty();
        assertThat(SoilChoiceToken.parsePlace(null)).isEmpty();
    }

    @Test
    void parseNumber_acceptsTheNumberTheScreenDrewAndNothingElse() {
        assertThat(SoilChoiceToken.parseNumber("2")).hasValue(2);
        assertThat(SoilChoiceToken.parseNumber(" 2. ")).hasValue(2);
        assertThat(SoilChoiceToken.parseNumber("Opção 3")).hasValue(3);
        assertThat(SoilChoiceToken.parseNumber("método 1")).hasValue(1);
        assertThat(SoilChoiceToken.parseNumber("2. antigo.pdf")).isEmpty();
        assertThat(SoilChoiceToken.parseNumber("antigo.pdf")).isEmpty();
        assertThat(SoilChoiceToken.parseNumber(null)).isEmpty();
    }

    @Test
    void of_titlesDifferingOnlyInCaseAndSpaces_levaAPosicao() {
        List<SoilChoiceOption> options = List.of(
                new SoilChoiceOption("Laudo.pdf", null),
                new SoilChoiceOption("laudo.pdf ", null));

        assertThat(SoilChoiceToken.of(options, 1)).isEqualTo("laudo.pdf (2º da lista)");
        assertThat(SoilChoiceToken.of(options, 0)).isEqualTo("Laudo.pdf (1º da lista)");
    }

    @Test
    void sameTitle_aspasDuplasESimples_saoIguais() {
        // O botão troca " por ' no pedido; a volta tem de casar com o título do banco.
        assertThat(SoilChoiceToken.sameTitle("laudo \"A\".pdf", "laudo 'A'.pdf")).isTrue();
        assertThat(SoilChoiceToken.sameTitle("Laudo  A.pdf", "laudo a.pdf")).isTrue();
        assertThat(SoilChoiceToken.sameTitle("laudo A.pdf", "laudo B.pdf")).isFalse();
    }
}
