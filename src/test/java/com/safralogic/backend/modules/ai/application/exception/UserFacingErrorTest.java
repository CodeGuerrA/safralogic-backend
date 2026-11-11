package com.safralogic.backend.modules.ai.application.exception;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.soilanalysis.application.exception.SoilAnalysisNotFoundException;
import com.safralogic.backend.shared.exception.DomainRuleException;

/** O que o assistente mostra: motivo de negócio sim; detalhe técnico (SQL, URL, resposta de terceiros) não. */
class UserFacingErrorTest {

    @Test
    void technicalFailure_hidesTheDetail() {
        String text = UserFacingError.of("Erro ao agendar operação",
                new RuntimeException("could not execute statement [jdbc:postgresql://db-interno:5432/safra]"));

        assertThat(text).isEqualTo("Erro ao agendar operação. Tente novamente em instantes.");
        assertThat(text).doesNotContain("jdbc").doesNotContain("db-interno");
    }

    @Test
    void businessError_keepsItsMessage() {
        SoilAnalysisNotFoundException notFound = new SoilAnalysisNotFoundException(42L);

        String text = UserFacingError.of("Erro ao consultar análises de solo", notFound);

        assertThat(text).startsWith("Erro ao consultar análises de solo: ").contains(notFound.getMessage());
    }

    @Test
    void domainRefusal_keepsItsMessage() {
        DomainRuleException refusal = new DomainRuleException("agro-calculation.zero-total-cec",
                "CTC total igual a zero: saturação por bases indefinida") {
        };

        String text = UserFacingError.of("Erro ao calcular", new IllegalStateException("tool failed", refusal));

        assertThat(text).isEqualTo("Erro ao calcular: CTC total igual a zero: saturação por bases indefinida");
    }

    @Test
    void businessErrorWrappedByTheFramework_isStillRecognised() {
        SoilAnalysisNotFoundException notFound = new SoilAnalysisNotFoundException(7L);

        String text = UserFacingError.of("Erro", new IllegalStateException("tool failed", notFound));

        assertThat(text).contains(notFound.getMessage());
    }
}
