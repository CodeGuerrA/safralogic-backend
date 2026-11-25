package com.safralogic.backend.shared.util;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.stream.LongStream;

import org.junit.jupiter.api.Test;

class IdBatchesTest {

    @Test
    void splitsIntoBatchesOfTheGivenSize_keepingTheOrder() {
        assertThat(IdBatches.of(List.of(1L, 2L, 3L, 4L, 5L), 2)).containsExactly(List.of(1L, 2L), List.of(3L, 4L),
                List.of(5L));
    }

    @Test
    void repeatedIdsEnterOnlyOnce() {
        assertThat(IdBatches.of(List.of(7L, 7L, 8L, 7L), 10)).containsExactly(List.of(7L, 8L));
    }

    @Test
    void emptyInput_givesNoBatch() {
        assertThat(IdBatches.of(List.of())).isEmpty();
    }

    @Test
    void defaultSizeIsOneThousand() {
        List<Long> ids = LongStream.rangeClosed(1, 2_500).boxed().toList();

        assertThat(IdBatches.of(ids)).extracting(List::size).containsExactly(1_000, 1_000, 500);
    }

    @Test
    void sizeBelowOne_isRefused() {
        assertThatThrownBy(() -> IdBatches.of(List.of(1L), 0)).isInstanceOf(IllegalArgumentException.class);
    }
}
