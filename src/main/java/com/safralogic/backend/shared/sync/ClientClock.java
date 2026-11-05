package com.safralogic.backend.shared.sync;

import static com.safralogic.backend.shared.util.BrazilDateTime.ZONE;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * Relógio do aparelho não é de confiança: data de campo acima de 24 h no futuro é recusada (422).
 * A regra de negócio continua no servidor; o horário do cliente só é guardado junto (occurredAtClient).
 */
public final class ClientClock {

    static final Duration TOLERANCE = Duration.ofHours(24);

    private ClientClock() {
    }

    public static Instant requireNotFarFuture(OffsetDateTime sent, String field, Instant now) {
        if (sent == null) {
            return null;
        }
        Instant instant = sent.toInstant();
        if (instant.isAfter(now.plus(TOLERANCE))) {
            throw new ClientDateInFutureException(field);
        }
        return instant;
    }

    public static Instant requireNotFarFuture(Instant sent, String field, Instant now) {
        if (sent != null && sent.isAfter(now.plus(TOLERANCE))) {
            throw new ClientDateInFutureException(field);
        }
        return sent;
    }

    public static LocalDate requireNotFarFuture(LocalDate sent, String field, Instant now) {
        if (sent == null) {
            return null;
        }
        if (sent.isAfter(now.atZone(ZONE).toLocalDate().plusDays(1))) {
            throw new ClientDateInFutureException(field);
        }
        return sent;
    }
}
