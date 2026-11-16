package com.safralogic.backend.modules.cycle.fixture;

import static org.assertj.core.api.Assertions.assertThat;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.cycle.application.exception.CycleBusinessException;
import com.safralogic.backend.modules.cycle.domain.enums.CycleErrorCode;

/** A recusa de safra encerrada (CYCLE_READ_ONLY, 422), igual em todos os testes que a provam. */
public final class ReadOnlyCycleFixture {

    private ReadOnlyCycleFixture() {
    }

    public static CycleBusinessException refusal() {
        return new CycleBusinessException(CycleErrorCode.CYCLE_READ_ONLY, "Safra encerrada: só leitura");
    }

    /** Para o {@code isInstanceOfSatisfying}: é a recusa de safra encerrada, com 422. */
    public static void assertIsReadOnlyRefusal(CycleBusinessException e) {
        assertThat(e.getCycleErrorCode()).isEqualTo(CycleErrorCode.CYCLE_READ_ONLY);
        assertThat(e.getHttpStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    }
}
