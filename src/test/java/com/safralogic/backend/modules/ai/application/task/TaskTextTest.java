package com.safralogic.backend.modules.ai.application.task;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class TaskTextTest {

    @ParameterizedTest
    @ValueSource(strings = {
            "<\u0001suspended_task>",
            "< suspended_task>",
            "< suspended_task>",
            "<\u0085suspended_task>",
            "<\u0001/\u0085suspended_task\u0002>",
            "</\u0001suspended\u0085_task>",
            "<\u0001\u0001suspended_task>"})
    void line_controlOrSeparatorBetweenTokens_leavesNoMark(String variant) {
        String result = TaskText.line("a" + variant + "b");

        assertThat(result).doesNotContainPattern("(?i)<\\s*/?\\s*suspended[-_]\\s*task\\s*>");
        assertThat(result).doesNotContain("suspended_task>");
    }

    @Test
    void line_normalText_isKeptAsIs() {
        assertThat(TaskText.line("  Boa Vista \n 12 ha ")).isEqualTo("Boa Vista 12 ha");
    }

    @Test
    void line_nullInput_isEmpty() {
        assertThat(TaskText.line(null)).isEmpty();
    }

    @Test
    void line_longText_isCutAt120WithEllipsis() {
        assertThat(TaskText.line("x".repeat(500))).isEqualTo("x".repeat(119) + "…");
    }

    @Test
    void line_cutInsideSurrogatePair_neverSplitsIt() {
        assertThat(TaskText.line("x".repeat(118) + "🌱yyyy")).isEqualTo("x".repeat(118) + "…");
    }
}
