package com.safralogic.backend.shared.util;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** "no talhão" + "Talhão 01" vira "no Talhão 01": a regra única do chat e da calculadora. */
class NamedPhraseTest {

    @Test
    void of_nameStartingWithTheNoun_dropsTheRepeatedNoun() {
        assertThat(NamedPhrase.of("do talhão", "Talhão 1")).isEqualTo("do Talhão 1");
        assertThat(NamedPhrase.of("Qual laudo do talhão", "Talhao Guerra")).isEqualTo("Qual laudo do Talhao Guerra");
    }

    @Test
    void of_nameWithoutTheNoun_keepsThePhrase() {
        assertThat(NamedPhrase.of("do talhão", "Norte")).isEqualTo("do talhão Norte");
    }

    /** Nome que não veio (o modelo pode não mandar): a frase fica sozinha, sem "null" e sem exceção. */
    @Test
    void of_missingName_keepsOnlyThePhrase() {
        assertThat(NamedPhrase.of("cadastro do talhão", null)).isEqualTo("cadastro do talhão");
        assertThat(NamedPhrase.of("cadastro do talhão", "  ")).isEqualTo("cadastro do talhão");
    }

    @Test
    void lead_isWhatGoesBeforeTheName() {
        assertThat(NamedPhrase.lead("na fazenda", "Fazenda Boa Vista")).isEqualTo("na");
        assertThat(NamedPhrase.lead("na fazenda", "Boa Vista")).isEqualTo("na fazenda");
    }
}
