package com.safralogic.backend.modules.sync.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Base64;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.sync.application.exception.SyncBusinessException;
import com.safralogic.backend.modules.sync.domain.enums.SyncEntity;
import com.safralogic.backend.modules.sync.domain.model.SyncCursor;
import com.safralogic.backend.modules.sync.domain.model.SyncPosition;

class SyncCursorCodecTest {

    private final SyncCursorCodec codec = new SyncCursorCodec();
    private final LocalDateTime at = LocalDateTime.of(2026, 11, 5, 10, 30, 15, 123_456_000);

    private static String b64(String raw) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }

    private void assertBadRequest(String cursor, SyncEntity entity) {
        assertThatThrownBy(() -> codec.decode(cursor, entity)).isInstanceOfSatisfying(SyncBusinessException.class,
                e -> assertThat(e.getHttpStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
    }

    @Test
    void roundTripKeepsPositionAndIssueTimeToTheMicrosecond() {
        SyncCursor original = new SyncCursor(new SyncPosition(at, 42), at.plusHours(1));

        SyncCursor decoded = codec.decode(codec.encode(SyncEntity.OPERATION, original), SyncEntity.OPERATION);

        assertThat(decoded).isEqualTo(original);
    }

    @Test
    void roundTripKeepsTheReadStartOfAContinuationCursor() {
        SyncCursor original = new SyncCursor(new SyncPosition(at, 42), at.plusHours(1), at.plusMinutes(59));

        SyncCursor decoded = codec.decode(codec.encode(SyncEntity.OPERATION, original), SyncEntity.OPERATION);

        assertThat(decoded).isEqualTo(original);
        assertThat(decoded.continuesARead()).isTrue();
    }

    @Test
    void aFiveFieldCursorAlreadyInTheFieldIsStillReadAsAnEndOfReadCursor() {
        SyncCursor decoded = codec.decode(b64("v1|operations|1000000|7|2000000"), SyncEntity.OPERATION);

        assertThat(decoded.position().id()).isEqualTo(7);
        assertThat(decoded.continuesARead()).isFalse();
    }

    @Test
    void cursorOfAnotherEntityIsRejected() {
        String farmCursor = codec.encode(SyncEntity.FARM, new SyncCursor(new SyncPosition(at, 1), at));

        assertBadRequest(farmCursor, SyncEntity.OPERATION);
    }

    @Test
    void hostileInputsAreRejectedWithTheSameBadRequest() {
        assertBadRequest("", SyncEntity.OPERATION);
        assertBadRequest("não é base64 %%", SyncEntity.OPERATION);
        assertBadRequest("A".repeat(SyncCursorCodec.MAX_LENGTH + 1), SyncEntity.OPERATION);
        assertBadRequest(b64("v2|operations|1|1|1"), SyncEntity.OPERATION); // versão desconhecida
        assertBadRequest(b64("v1|operations|abc|1|1"), SyncEntity.OPERATION); // número ilegível
        assertBadRequest(b64("v1|operations|1|-5|1"), SyncEntity.OPERATION); // id negativo
        assertBadRequest(b64("v1|operations|1|1"), SyncEntity.OPERATION); // campo faltando
        assertBadRequest(b64("v1|operations|9223372036854775807|1|1"), SyncEntity.OPERATION); // ano ~294247
        assertBadRequest(b64("v1|operations|-9223372036854775808|1|1"), SyncEntity.OPERATION); // ano negativo
        assertBadRequest(b64("v1|operations|0|1|99999999999999999999"), SyncEntity.OPERATION); // estoura long
        assertBadRequest(b64("v1|operations|1|1|1|extra"), SyncEntity.OPERATION);
        assertBadRequest(b64("v1|operations|1|1|1|9223372036854775807"), SyncEntity.OPERATION); // início fora da faixa
        assertBadRequest(b64("v1|operations|1|1|1|1|1"), SyncEntity.OPERATION); // campo sobrando
    }

    @Test
    void theErrorMessageNeverEchoesTheInput() {
        assertThatThrownBy(() -> codec.decode(b64("v1|operations|SEGREDO|1|1"), SyncEntity.OPERATION))
                .hasMessageNotContaining("SEGREDO");
    }
}
