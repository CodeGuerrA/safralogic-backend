package com.safralogic.backend.modules.user.infrastructure.external.redis.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.script.RedisScript;

import com.safralogic.backend.modules.user.domain.dto.EmailChangeProgress;
import com.safralogic.backend.modules.user.domain.dto.EmailChangeProgress.Outcome;
import com.safralogic.backend.modules.user.domain.dto.EmailChangeSide;
import com.safralogic.backend.modules.user.domain.dto.PendingEmailChange;

/**
 * O Redis é mock: aqui se confere o que o adaptador grava, com que chaves e argumentos chama os scripts e
 * como lê a resposta deles. A atomicidade em si é do Redis (um script roda inteiro, sem comando no meio) e
 * não se prova com mock: ver a nota da entrega sobre rodar os scripts num Redis de verdade.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@SuppressWarnings({ "unchecked", "rawtypes" })
class RedisEmailChangeAdapterTest {

    private static final Instant EXPIRES = Instant.parse("2026-11-16T13:00:00Z");
    private static final PendingEmailChange PENDING = PendingEmailChange.requested("u1", "novo@fazenda.com",
            "hn", "hc", "hx", EXPIRES);

    @Mock private StringRedisTemplate redis;
    @Mock private ValueOperations<String, String> values;
    @Mock private HashOperations<String, Object, Object> hashes;

    private RedisEmailChangeAdapter adapter;

    @BeforeEach
    void setUp() {
        when(redis.opsForValue()).thenReturn(values);
        when(redis.opsForHash()).thenReturn((HashOperations) hashes);
        adapter = new RedisEmailChangeAdapter(redis);
    }

    @Test
    void save_writesTheHashAndTheThreeLinkKeysWithTheValidityAsTtl_andNeverTheRawToken() {
        adapter.save(PENDING, Duration.ofHours(1));

        ArgumentCaptor<Map<String, String>> fields = ArgumentCaptor.forClass(Map.class);
        verify(hashes).putAll(eq("email-change:user:u1"), fields.capture());
        assertThat(fields.getValue()).containsEntry("email", "novo@fazenda.com").containsEntry("newHash", "hn")
                .containsEntry("currentHash", "hc").containsEntry("cancelHash", "hx")
                .containsEntry("expires", String.valueOf(EXPIRES.getEpochSecond()))
                .containsEntry("newDone", "0").containsEntry("currentDone", "0");
        verify(redis).expire("email-change:user:u1", Duration.ofHours(1));
        verify(values).set("email-change:confirm-new:hn", "u1", Duration.ofHours(1));
        verify(values).set("email-change:confirm-current:hc", "u1", Duration.ofHours(1));
        verify(values).set("email-change:cancel:hx", "u1", Duration.ofHours(1));
    }

    @Test
    void save_dropsTheLinksOfThePreviousRequest() {
        when(hashes.entries("email-change:user:u1")).thenReturn((Map) Map.of("email", "velho@x.com",
                "newHash", "on", "currentHash", "oc", "cancelHash", "ox",
                "expires", String.valueOf(EXPIRES.getEpochSecond()), "newDone", "0", "currentDone", "1"));

        adapter.save(PENDING, Duration.ofHours(1));

        verify(redis).delete("email-change:confirm-new:on");
        verify(redis).delete("email-change:confirm-current:oc");
        verify(redis).delete("email-change:cancel:ox");
        verify(redis).delete("email-change:user:u1");
    }

    @Test
    void findByUser_parsesTheHashIncludingWhoAlreadyConfirmed() {
        when(hashes.entries("email-change:user:u1")).thenReturn((Map) Map.of("email", "novo@fazenda.com",
                "newHash", "hn", "currentHash", "hc", "cancelHash", "hx",
                "expires", String.valueOf(EXPIRES.getEpochSecond()), "newDone", "1", "currentDone", "0"));

        assertThat(adapter.findByUser("u1")).contains(
                new PendingEmailChange("u1", "novo@fazenda.com", "hn", "hc", "hx", EXPIRES, true, false));
        when(hashes.entries("email-change:user:u2")).thenReturn(Map.of());
        assertThat(adapter.findByUser("u2")).isEmpty();
    }

    @Test
    void confirm_runsTheAtomicScriptOnBothCandidateKeys_andReadsTheCompletedReply() {
        when(redis.execute(any(RedisScript.class), anyList(), any(Object[].class))).thenReturn(List.of(
                "COMPLETED", "CURRENT", "u1", "novo@fazenda.com", "hn", "hc", "hx",
                String.valueOf(EXPIRES.getEpochSecond()), "1", "1"));

        EmailChangeProgress progress = adapter.confirm("hc");

        ArgumentCaptor<List<String>> keys = ArgumentCaptor.forClass(List.class);
        verify(redis).execute(any(RedisScript.class), keys.capture(), eq("hc"), eq("email-change:user:"),
                eq("email-change:confirm-new:"), eq("email-change:confirm-current:"), eq("email-change:cancel:"));
        assertThat(keys.getValue()).containsExactly("email-change:confirm-new:hc", "email-change:confirm-current:hc");
        assertThat(progress.outcome()).isEqualTo(Outcome.COMPLETED);
        assertThat(progress.side()).isEqualTo(EmailChangeSide.CURRENT);
        assertThat(progress.pending()).isEqualTo(
                new PendingEmailChange("u1", "novo@fazenda.com", "hn", "hc", "hx", EXPIRES, true, true));
    }

    @Test
    void confirm_readsTheWaitingReply_andAnInvalidOne() {
        when(redis.execute(any(RedisScript.class), anyList(), any(Object[].class)))
                .thenReturn(List.of("WAITING_OTHER", "NEW", "u1", "novo@fazenda.com", "hn", "hc", "hx",
                        String.valueOf(EXPIRES.getEpochSecond()), "1", "0"))
                .thenReturn(List.of("INVALID"))
                .thenReturn(null);

        EmailChangeProgress waiting = adapter.confirm("hn");
        assertThat(waiting.outcome()).isEqualTo(Outcome.WAITING_OTHER);
        assertThat(waiting.pending().currentConfirmed()).isFalse();
        assertThat(adapter.confirm("zz").outcome()).isEqualTo(Outcome.INVALID);
        assertThat(adapter.confirm("zz").outcome()).isEqualTo(Outcome.INVALID);
    }

    @Test
    void cancel_runsItsAtomicScript_andAnEmptyReplyMeansTheLinkNoLongerCounts() {
        when(redis.execute(any(RedisScript.class), anyList(), any(Object[].class)))
                .thenReturn(List.of("u1", "novo@fazenda.com", "hn", "hc", "hx",
                        String.valueOf(EXPIRES.getEpochSecond()), "0", "1"))
                .thenReturn(List.of());

        assertThat(adapter.cancel("hx")).contains(
                new PendingEmailChange("u1", "novo@fazenda.com", "hn", "hc", "hx", EXPIRES, false, true));
        assertThat(adapter.cancel("hx")).isEmpty();
        verify(redis, org.mockito.Mockito.times(2)).execute(any(RedisScript.class), eq(List.of("email-change:cancel:hx")), eq("hx"),
                eq("email-change:user:"), eq("email-change:confirm-new:"), eq("email-change:confirm-current:"));
    }

    /* A garantia de quem apaga a chave da troca vence está no próprio texto dos scripts: um GETDEL do link e a
       retirada da troca (DEL da chave user) acontecem no mesmo script, sem comando de outro cliente no meio. */
    @Test
    void bothDecidingScripts_spendTheLinkAndRemoveTheChangeInsideTheSameScript() {
        assertThat(RedisEmailChangeAdapter.CONFIRM_SCRIPT).contains("GETDEL").contains("redis.call('DEL', userKey");
        assertThat(RedisEmailChangeAdapter.CANCEL_SCRIPT).contains("GETDEL").contains("redis.call('DEL', userKey");
    }

    @Test
    void restore_putsTheChangeBackWithoutTheLinkOfWhoAlreadyConfirmed_andNeverOverwritesANewerRequest() {
        PendingEmailChange newerCheck = new PendingEmailChange("u1", "novo@fazenda.com", "hn", "hc", "hx", EXPIRES,
                true, false);

        adapter.restore(newerCheck, Duration.ofMinutes(10));

        verify(hashes).putAll(eq("email-change:user:u1"), any(Map.class));
        verify(values, never()).set(eq("email-change:confirm-new:hn"), any(), any(Duration.class));
        verify(values).set("email-change:confirm-current:hc", "u1", Duration.ofMinutes(10));
        verify(values).set("email-change:cancel:hx", "u1", Duration.ofMinutes(10));

        when(redis.hasKey("email-change:user:u1")).thenReturn(true);
        org.mockito.Mockito.clearInvocations(hashes);
        adapter.restore(newerCheck, Duration.ofMinutes(10));
        verify(hashes, never()).putAll(any(), any());
    }
}
