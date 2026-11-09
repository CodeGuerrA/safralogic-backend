package com.safralogic.backend.modules.reports.domain.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.reports.domain.enums.ReportFailureCode;
import com.safralogic.backend.modules.reports.domain.enums.ReportStatus;

/** O pedido só sai de GENERATING, e só uma vez: pronto ou falho não voltam. */
class ReportStatusTransitionTest {

    private Report generating() {
        return Report.builder().id(1L).status(ReportStatus.GENERATING).build();
    }

    @Test
    void generating_becomesReady_withoutFailureCode() {
        Report ready = generating().markReady();

        assertThat(ready.getStatus()).isEqualTo(ReportStatus.READY);
        assertThat(ready.getFailureCode()).isNull();
        assertThat(ready.isReady()).isTrue();
    }

    @Test
    void generating_becomesFailed_withTheReason() {
        Report failed = generating().markFailed(ReportFailureCode.STORAGE_UNAVAILABLE);

        assertThat(failed.getStatus()).isEqualTo(ReportStatus.FAILED);
        assertThat(failed.getFailureCode()).isEqualTo(ReportFailureCode.STORAGE_UNAVAILABLE);
        assertThat(failed.isReady()).isFalse();
    }

    @Test
    void finishedReports_doNotMoveAgain() {
        Report ready = generating().markReady();
        Report failed = generating().markFailed(ReportFailureCode.GENERATION_ERROR);

        assertThatThrownBy(() -> ready.markFailed(ReportFailureCode.INTERRUPTED)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(failed::markReady).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> Report.builder().build().markReady()).isInstanceOf(IllegalStateException.class);
    }
}
