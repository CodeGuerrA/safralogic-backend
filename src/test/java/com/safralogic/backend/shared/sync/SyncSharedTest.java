package com.safralogic.backend.shared.sync;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

class SyncSharedTest {

    private final IfMatchPrecondition precondition = new IfMatchPrecondition();

    @AfterEach
    void clearRequest() {
        RequestContextHolder.resetRequestAttributes();
    }

    private void request(String method, String ifMatch) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, "/x");
        if (ifMatch != null) {
            request.addHeader("If-Match", ifMatch);
        }
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }

    // ---------- ETag ----------

    @Test
    void etagUsesUpdatedAtAndFallsBackToCreatedAt() {
        LocalDateTime created = LocalDateTime.of(2026, 11, 5, 10, 0, 0);
        LocalDateTime updated = created.plusMinutes(3);

        assertThat(ETags.of(created, updated)).isNotEqualTo(ETags.of(created, null));
        assertThat(ETags.of(created, null)).isEqualTo(ETags.of(null, created));
        assertThat(ETags.of(null, null)).isEmpty();
    }

    @Test
    void etagIgnoresNanosBelowTheDatabasePrecision() {
        LocalDateTime inMemory = LocalDateTime.of(2026, 11, 5, 10, 0, 0, 123_456_789);
        LocalDateTime reloaded = LocalDateTime.of(2026, 11, 5, 10, 0, 0, 123_456_000);

        assertThat(ETags.of(null, inMemory)).isEqualTo(ETags.of(null, reloaded));
    }

    @Test
    void ifMatchUsesStrongComparison() {
        String current = "\"123\"";

        assertThat(ETags.matches("\"123\"", current)).isTrue();
        assertThat(ETags.matches("\"1\", \"123\"", current)).isTrue();
        assertThat(ETags.matches("*", current)).isTrue();
        assertThat(ETags.matches("W/\"123\"", current)).isFalse();
        assertThat(ETags.matches("\"124\"", current)).isFalse();
        assertThat(ETags.matches("\"123\"", null)).isFalse();
    }

    // ---------- If-Match ----------

    @Test
    void withoutHeaderNothingIsChecked() {
        request("PUT", null);
        precondition.verify(LocalDateTime.now(), null);
    }

    @Test
    void outsideRequestContextNothingIsChecked() {
        precondition.verify(LocalDateTime.now(), null);
    }

    @Test
    void headerOnPostIsIgnored() {
        request("POST", "\"nope\"");
        precondition.verify(LocalDateTime.now(), null);
    }

    @Test
    void staleHeaderOnPutIsRejectedWith412() {
        LocalDateTime created = LocalDateTime.of(2026, 11, 5, 10, 0);
        String stale = ETags.of(created, null).orElseThrow();
        request("PUT", stale);

        assertThatThrownBy(() -> precondition.verify(created, created.plusSeconds(1)))
                .isInstanceOf(PreconditionFailedException.class)
                .extracting("httpStatus").hasToString("412 PRECONDITION_FAILED");
    }

    @Test
    void currentHeaderOnPatchPasses() {
        LocalDateTime created = LocalDateTime.of(2026, 11, 5, 10, 0);
        request("PATCH", ETags.of(created, created.plusSeconds(1)).orElseThrow());

        precondition.verify(created, created.plusSeconds(1));
    }

    @Test
    void recordWithoutAnyVersionNeverMatchesASpecificTag() {
        request("PUT", "\"1\"");

        assertThatThrownBy(() -> precondition.verify(null, null)).isInstanceOf(PreconditionFailedException.class);
    }

    // ---------- Relógio do aparelho ----------

    @Test
    void dateUpTo24hAheadIsAcceptedAndBeyondIsRejected() {
        Instant now = Instant.parse("2026-11-05T12:00:00Z");

        assertThat(ClientClock.requireNotFarFuture(Instant.parse("2026-11-06T11:00:00Z"), "startedAt", now))
                .isEqualTo(Instant.parse("2026-11-06T11:00:00Z"));
        assertThatThrownBy(() -> ClientClock.requireNotFarFuture(Instant.parse("2026-11-06T12:00:01Z"), "startedAt", now))
                .isInstanceOf(ClientDateInFutureException.class);
        assertThat(ClientClock.requireNotFarFuture((Instant) null, "startedAt", now)).isNull();
    }

    @Test
    void dayAfterTomorrowIsRejectedButTomorrowIsAccepted() {
        Instant now = Instant.parse("2026-11-05T12:00:00Z");

        assertThat(ClientClock.requireNotFarFuture(LocalDate.of(2026, 11, 6), "startedOn", now)).isNotNull();
        assertThatThrownBy(() -> ClientClock.requireNotFarFuture(LocalDate.of(2026, 11, 7), "startedOn", now))
                .isInstanceOf(ClientDateInFutureException.class);
    }

    // ---------- Criação idempotente ----------

    @Test
    void withoutKeyAlwaysCreates() {
        AtomicInteger creations = new AtomicInteger();

        ClientRequestResult<String> result = IdempotentCreation.run(null, Optional::empty, s -> true,
                () -> "n" + creations.incrementAndGet());

        assertThat(result.created()).isTrue();
        assertThat(result.value()).isEqualTo("n1");
    }

    @Test
    void replayReturnsTheExistingRecordWithoutCreating() {
        ClientRequestResult<String> result = IdempotentCreation.run(UUID.randomUUID(), () -> Optional.of("old"),
                s -> true, () -> {
                    throw new AssertionError("não deve criar");
                });

        assertThat(result.created()).isFalse();
        assertThat(result.value()).isEqualTo("old");
    }

    @Test
    void sameKeyOnAnotherTargetIs409() {
        assertThatThrownBy(() -> IdempotentCreation.run(UUID.randomUUID(), () -> Optional.of("old"), s -> false,
                () -> "new")).isInstanceOf(ClientRequestConflictException.class)
                .extracting("httpStatus").hasToString("409 CONFLICT");
    }

    @Test
    void aModuleCanSupplyItsOwn409ForBothWaysOfFindingTheKeyOnAnotherTarget() {
        class ModuleConflict extends RuntimeException {
            ModuleConflict(UUID key) {
                super("já usado: " + key);
            }
        }

        // reenvio antes de criar: o registro da chave é de outro alvo
        assertThatThrownBy(() -> IdempotentCreation.run(UUID.randomUUID(), () -> Optional.of("old"), s -> false,
                () -> "new", ModuleConflict::new)).isInstanceOf(ModuleConflict.class);
        // corrida perdida contra um registro excluído: a chave está presa e não se acha o registro
        assertThatThrownBy(() -> IdempotentCreation.run(UUID.randomUUID(), Optional::empty, s -> true, () -> {
            throw new DuplicateClientRequestException(null);
        }, ModuleConflict::new)).isInstanceOf(ModuleConflict.class);
    }

    @Test
    void lostRaceRereadsTheWinner() {
        AtomicInteger lookups = new AtomicInteger();

        ClientRequestResult<String> result = IdempotentCreation.run(UUID.randomUUID(),
                () -> lookups.incrementAndGet() == 1 ? Optional.empty() : Optional.of("winner"), s -> true,
                () -> {
                    throw new DuplicateClientRequestException(null);
                });

        assertThat(result.created()).isFalse();
        assertThat(result.value()).isEqualTo("winner");
    }

    @Test
    void lostRaceAgainstADeletedRecordIs409() {
        assertThatThrownBy(() -> IdempotentCreation.run(UUID.randomUUID(), Optional::empty, s -> true, () -> {
            throw new DuplicateClientRequestException(null);
        })).isInstanceOf(ClientRequestConflictException.class);
    }

    @Test
    void failureWhileCreating_butTheKeyAlreadyHasARecord_isAReplay() {
        AtomicInteger lookups = new AtomicInteger();

        ClientRequestResult<String> result = IdempotentCreation.run(UUID.randomUUID(),
                () -> lookups.incrementAndGet() == 1 ? Optional.empty() : Optional.of("winner"), s -> true,
                () -> {
                    throw new IllegalStateException("e-mail já cadastrado");
                });

        assertThat(result.created()).isFalse();
        assertThat(result.value()).isEqualTo("winner");
    }

    @Test
    void failureWhileCreating_withNoRecordForTheKey_propagates() {
        assertThatThrownBy(() -> IdempotentCreation.run(UUID.randomUUID(), Optional::empty, s -> true, () -> {
            throw new IllegalStateException("e-mail já cadastrado");
        })).isInstanceOf(IllegalStateException.class);
    }
}
