package com.safralogic.backend.modules.sync.application.service;

import java.nio.charset.StandardCharsets;
import java.time.DateTimeException;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Base64;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.sync.application.exception.SyncBusinessException;
import com.safralogic.backend.modules.sync.domain.enums.SyncEntity;
import com.safralogic.backend.modules.sync.domain.enums.SyncErrorCode;
import com.safralogic.backend.modules.sync.domain.model.SyncCursor;
import com.safralogic.backend.modules.sync.domain.model.SyncPosition;

/**
 * Cursor opaco para o cliente, sem assinatura: o dono vem do JWT e o feed sempre filtra por ele, então
 * mexer no cursor só muda a posição dentro dos dados da própria conta. Entrada hostil mesmo assim: texto
 * grande, base64 quebrado, versão errada, número ilegível ou cursor de outra entidade viram o mesmo erro
 * 400, sem dizer qual parte falhou.
 *
 * <p>Formato: base64url("v1|caminho|microssegundos|id|emitidoEmMicros"), com um sexto campo
 * "|inicioDaLeituraEmMicros" só no cursor de continuação (página com mais páginas depois).
 */
@Component
public class SyncCursorCodec {

    private static final String VERSION = "v1";
    private static final LocalDateTime EPOCH = LocalDateTime.of(1970, 1, 1, 0, 0);
    private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder DECODER = Base64.getUrlDecoder();
    // O cursor legítimo tem uns 90 caracteres; recusa o resto antes de decodificar.
    static final int MAX_LENGTH = 200;
    private static final int SETTLED_PARTS = 5;
    private static final int CONTINUATION_PARTS = 6;
    private static final int MIN_YEAR = 1900;
    private static final int MAX_YEAR = 2200;

    public String encode(SyncEntity entity, SyncCursor cursor) {
        String payload = String.join("|", VERSION, entity.getPath(),
                Long.toString(micros(cursor.position().changedAt())),
                Long.toString(cursor.position().id()),
                Long.toString(micros(cursor.issuedAt())));
        if (cursor.continuesARead()) {
            payload += "|" + micros(cursor.readStartedAt());
        }
        return ENCODER.encodeToString(payload.getBytes(StandardCharsets.UTF_8));
    }

    public SyncCursor decode(String cursor, SyncEntity entity) {
        if (cursor == null || cursor.isEmpty() || cursor.length() > MAX_LENGTH) {
            throw invalid();
        }
        try {
            String[] parts = new String(DECODER.decode(cursor), StandardCharsets.UTF_8).split("\\|", -1);
            boolean knownShape = parts.length == SETTLED_PARTS || parts.length == CONTINUATION_PARTS;
            if (!knownShape || !VERSION.equals(parts[0]) || !entity.getPath().equals(parts[1])) {
                throw invalid();
            }
            long id = Long.parseLong(parts[3]);
            if (id < 0) {
                throw invalid();
            }
            LocalDateTime readStartedAt = parts.length == CONTINUATION_PARTS ? fromMicros(parts[5]) : null;
            return new SyncCursor(new SyncPosition(fromMicros(parts[2]), id), fromMicros(parts[4]), readStartedAt);
        } catch (IllegalArgumentException | DateTimeException | ArithmeticException e) {
            // base64 quebrado, número ilegível ou data fora do alcance: tudo é cursor inválido
            throw invalid();
        }
    }

    private static long micros(LocalDateTime time) {
        return ChronoUnit.MICROS.between(EPOCH, time);
    }

    private static LocalDateTime fromMicros(String micros) {
        LocalDateTime time = EPOCH.plus(Long.parseLong(micros), ChronoUnit.MICROS);
        // Fora desta faixa o Postgres recusaria a comparação (erro 500); o cursor legítimo nunca sai dela.
        if (time.getYear() < MIN_YEAR || time.getYear() > MAX_YEAR) {
            throw invalid();
        }
        return time;
    }

    private static SyncBusinessException invalid() {
        return new SyncBusinessException(SyncErrorCode.SYNC_CURSOR_INVALID, "Cursor de sincronização recusado");
    }
}
