package com.safralogic.backend.modules.user.domain.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * O username é único por pessoa: o nome-base livre é usado como está; se já existe, ganha o próximo número
 * depois do maior já usado (nunca reaproveita um número que sobrou no meio).
 */
class UsernameGeneratorTest {

    private final UsernameGenerator generator = new UsernameGenerator();

    @Test
    void freeBaseName_isUsedAsIs() {
        assertThat(generator.generateUniqueUsername("ana.souza", List.of())).isEqualTo("ana.souza");
    }

    @Test
    void otherPeopleWithTheSamePrefix_doNotTakeTheBaseName() {
        // "ana.souzajr" começa com a base mas é outra pessoa; a base continua livre.
        assertThat(generator.generateUniqueUsername("ana.souza", List.of("ana.souzajr", "ana.souza5")))
                .isEqualTo("ana.souza");
    }

    @Test
    void takenBaseName_getsNumberTwo() {
        assertThat(generator.generateUniqueUsername("ana.souza", List.of("ana.souza"))).isEqualTo("ana.souza2");
    }

    @Test
    void takenBaseName_getsTheNumberAfterTheHighestOneInUse_notTheFirstGap() {
        List<String> existing = List.of("ana.souza", "ana.souza2", "ana.souza9");

        assertThat(generator.generateUniqueUsername("ana.souza", existing)).isEqualTo("ana.souza10");
    }

    @Test
    void nonNumericSuffixes_areIgnoredWhenCountingTheNextNumber() {
        List<String> existing = List.of("ana.souza", "ana.souzajr", "ana.souza3");

        assertThat(generator.generateUniqueUsername("ana.souza", existing)).isEqualTo("ana.souza4");
    }

    @Test
    void takenBaseNameWithOnlyNonNumericNeighbours_getsNumberTwo() {
        List<String> existing = List.of("ana.souza", "ana.souzajr");

        assertThat(generator.generateUniqueUsername("ana.souza", existing)).isEqualTo("ana.souza2");
    }
}
