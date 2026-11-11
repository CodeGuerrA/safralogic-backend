package com.safralogic.backend.modules.visit.infrastructure.repository.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;

/** O texto da coluna de fotos: o que entra como lista sai igual, e texto estragado não passa calado. */
class VisitPhotoListCodecTest {

    @Test
    void toKeys_nullOrBlankColumn_returnsEmptyList() {
        assertThat(VisitPhotoListCodec.toKeys(null)).isEmpty();
        assertThat(VisitPhotoListCodec.toKeys("  ")).isEmpty();
    }

    @Test
    void toKeys_jsonArrayOfKeys_keepsTheKeysInOrder() {
        assertThat(VisitPhotoListCodec.toKeys("[\"fotos/a.jpg\",\"fotos/b.jpg\"]"))
                .containsExactly("fotos/a.jpg", "fotos/b.jpg");
    }

    @Test
    void toKeys_legacyFullUrl_returnsOnlyTheObjectKey() {
        assertThat(VisitPhotoListCodec.toKeys("[\"http://minio:9000/safralogic/fotos-21-03-2026-a.jpg\"]"))
                .containsExactly("fotos-21-03-2026-a.jpg");
    }

    @Test
    void toKeys_textThatIsNotAList_failsInsteadOfReturningEmpty() {
        assertThatThrownBy(() -> VisitPhotoListCodec.toKeys("{not a list")).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> VisitPhotoListCodec.toKeys("{\"a\":1}")).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void toJson_emptyList_writesNullLikeAVisitThatNeverHadPhotos() {
        assertThat(VisitPhotoListCodec.toJson(List.of())).isNull();
    }

    @Test
    void toJson_keys_writesAPlainJsonArrayThatReadsBackEqual() {
        String json = VisitPhotoListCodec.toJson(List.of("fotos/a.jpg", "fotos/b.jpg"));

        assertThat(json).isEqualTo("[\"fotos/a.jpg\",\"fotos/b.jpg\"]");
        assertThat(VisitPhotoListCodec.toKeys(json)).containsExactly("fotos/a.jpg", "fotos/b.jpg");
    }
}
