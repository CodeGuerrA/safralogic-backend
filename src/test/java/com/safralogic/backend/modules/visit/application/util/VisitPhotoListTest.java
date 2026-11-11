package com.safralogic.backend.modules.visit.application.util;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;

class VisitPhotoListTest {

    @Test
    void absentOrBlankListIsEmpty() {
        assertThat(VisitPhotoList.stored(null)).isEmpty();
        assertThat(VisitPhotoList.stored("  ")).isEmpty();
        assertThat(VisitPhotoList.keys(null)).isEmpty();
    }

    @Test
    void storedKeepsTheListExactlyAsWritten() {
        assertThat(VisitPhotoList.stored("[\"fotos/a.jpg\",\"fotos/b.jpg\"]")).containsExactly("fotos/a.jpg", "fotos/b.jpg");
    }

    @Test
    void keysReducesAnOldFullUrlToItsObjectKey() {
        assertThat(VisitPhotoList.keys("[\"http://minio:9000/safralogic/fotos-21-03-2026-a.jpg\"]")).containsExactly("fotos-21-03-2026-a.jpg");
    }

    @Test
    void unreadableJsonFailsInTheStrictReadsAndIsEmptyInTheLenientOne() {
        assertThatThrownBy(() -> VisitPhotoList.stored("{not a list")).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> VisitPhotoList.keys("{\"a\":1}")).isInstanceOf(IllegalStateException.class);
        assertThat(VisitPhotoList.keysOrEmpty("{not a list")).isEmpty();
    }

    @Test
    void writeThenReadRoundTripsAndKeepsTheFormatOfAPlainJsonArray() {
        String json = VisitPhotoList.toJson(List.of("fotos/a.jpg", "fotos/b.jpg"));

        assertThat(json).isEqualTo("[\"fotos/a.jpg\",\"fotos/b.jpg\"]");
        assertThat(VisitPhotoList.stored(json)).containsExactly("fotos/a.jpg", "fotos/b.jpg");
    }
}
