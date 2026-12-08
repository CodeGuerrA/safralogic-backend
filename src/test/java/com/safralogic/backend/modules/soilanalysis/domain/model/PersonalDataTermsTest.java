package com.safralogic.backend.modules.soilanalysis.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Os termos do banco que cobrem o laudo: o laudo imprime o nome como o laboratório anotou ("Jose Pereira"), não como
 * o cadastro guarda ("José Pereira da Silva"), então cada nome vira as formas curtas que um laudo usa.
 */
class PersonalDataTermsTest {

    @Test
    void of_personName_addsTheFullNameAndTheShortFormsALabPrints() {
        PersonalDataTerms terms = PersonalDataTerms.of(List.of("José Pereira da Silva"), List.of());

        assertThat(terms.phrases()).contains("José Pereira da Silva", "José Silva", "José Pereira");
    }

    @Test
    void of_farmName_addsTheNameWithoutTheGenericPrefix() {
        PersonalDataTerms terms = PersonalDataTerms.of(List.of(), List.of("Fazenda Boa Vista"));

        assertThat(terms.phrases()).contains("Fazenda Boa Vista", "Boa Vista");
    }

    @Test
    void of_shortOrBlankValues_areDropped() {
        // "Sol" e "Ana" casariam dentro de qualquer palavra do laudo: cobririam demais sem proteger ninguém.
        PersonalDataTerms terms = PersonalDataTerms.of(Arrays.asList("Ana", null, " "), List.of("Sol"));

        assertThat(terms.phrases()).isEmpty();
        assertThat(terms.isEmpty()).isTrue();
    }

    @Test
    void none_hasNoPhrases() {
        assertThat(PersonalDataTerms.none().phrases()).isEmpty();
    }

    @Test
    void fold_ignoresAccentCaseSpacesAndPunctuation() {
        assertThat(PersonalDataTerms.fold("Jos é  PEREIRA-da Silva")).isEqualTo("josepereiradasilva");
    }
}
