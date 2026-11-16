package com.safralogic.backend.modules.ai.application.exception;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.soilanalysis.application.exception.SoilAnalysisNotFoundException;
import com.safralogic.backend.shared.exception.BusinessException;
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

        assertThat(text).isEqualTo("Erro ao consultar análises de solo: Análise de solo não encontrada");
    }

    @Test
    void internalIds_neverReachTheChat() {
        BusinessException withIds = new BusinessException("x", "Ciclo ativo não encontrado: cycleId=5, id=9 (fieldId=3)",
                HttpStatus.NOT_FOUND) {
        };

        String text = UserFacingError.of("Erro ao agendar", withIds);

        assertThat(text).isEqualTo("Erro ao agendar: Ciclo ativo não encontrado");
        assertThat(text).doesNotContain("cycleId").doesNotContain("id=").doesNotContain("5").doesNotContain("9");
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

        assertThat(text).isEqualTo("Erro: Análise de solo não encontrada");
    }
}
