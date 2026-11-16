package com.safralogic.backend.modules.user.infrastructure.external.redis.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import com.safralogic.backend.modules.user.domain.dto.PendingEmailChange;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class RedisEmailChangeAdapterTest {

    private static final Instant EXPIRES = Instant.parse("2026-11-16T13:00:00Z");
    private static final PendingEmailChange PENDING = new PendingEmailChange("u1", "novo@fazenda.com", "hc", "hx", EXPIRES);
    private static final String STORED = "novo@fazenda.com\nhc\nhx\n" + EXPIRES.getEpochSecond();

    @Mock private StringRedisTemplate redis;
    @Mock private ValueOperations<String, String> values;

    private RedisEmailChangeAdapter adapter;

    @BeforeEach
    void setUp() {
        when(redis.opsForValue()).thenReturn(values);
        adapter = new RedisEmailChangeAdapter(redis);
    }

    @Test
    void save_writesThreeKeysWithTheValidityAsTtl_andNeverTheRawToken() {
        adapter.save(PENDING, Duration.ofHours(1));

        verify(values).set("email-change:user:u1", STORED, Duration.ofHours(1));
        verify(values).set("email-change:confirm:hc", "u1", Duration.ofHours(1));
        verify(values).set("email-change:cancel:hx", "u1", Duration.ofHours(1));
    }

    @Test
    void save_dropsTheLinksOfThePreviousRequest() {
        when(values.get("email-change:user:u1")).thenReturn("velho@x.com\nold-c\nold-x\n" + EXPIRES.getEpochSecond());

        adapter.save(PENDING, Duration.ofHours(1));

        verify(redis).delete("email-change:confirm:old-c");
        verify(redis).delete("email-change:cancel:old-x");
    }

    @Test
    void confirmLink_isSingleUse_viaAtomicGetAndDelete() {
        when(values.getAndDelete("email-change:confirm:hc")).thenReturn("u1").thenReturn(null);
        when(values.get("email-change:user:u1")).thenReturn(STORED);

        assertThat(adapter.consumeByConfirmHash("hc")).contains(PENDING);
        // Segundo uso: a chave já não existe
        assertThat(adapter.consumeByConfirmHash("hc")).isEmpty();

        // A troca inteira some junto, inclusive o link irmão
        verify(redis).delete("email-change:cancel:hx");
        verify(redis).delete("email-change:user:u1");
    }

    @Test
    void unknownLink_isEmpty() {
        when(values.getAndDelete("email-change:confirm:zz")).thenReturn(null);
        assertThat(adapter.consumeByConfirmHash("zz")).isEmpty();
    }

    @Test
    void staleLink_neverTearsDownANewerRequest() {
        // O link velho aponta para o usuário, mas o pedido guardado agora tem outros hashes
        when(values.getAndDelete("email-change:confirm:velho")).thenReturn("u1");
        when(values.get("email-change:user:u1")).thenReturn(STORED);

        assertThat(adapter.consumeByConfirmHash("velho")).isEmpty();

        verify(redis, never()).delete("email-change:user:u1");
        verify(redis, never()).delete("email-change:cancel:hx");
    }

    @Test
    void cancelLink_consumesTheWholeChange() {
        when(values.getAndDelete("email-change:cancel:hx")).thenReturn("u1");
        when(values.get("email-change:user:u1")).thenReturn(STORED);

        assertThat(adapter.consumeByCancelHash("hx")).contains(PENDING);

        verify(redis).delete("email-change:confirm:hc");
    }

    @Test
    void findByUser_parsesTheStoredValue() {
        when(values.get("email-change:user:u1")).thenReturn(STORED);
        ArgumentCaptor<String> unused = ArgumentCaptor.forClass(String.class);
        assertThat(adapter.findByUser("u1")).contains(PENDING);
        assertThat(unused.getAllValues()).isEmpty();
    }
}
