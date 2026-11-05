package com.safralogic.backend.modules.user.infrastructure.external.redis.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

@ExtendWith(MockitoExtension.class)
class RedisPasswordRecoveryCodeAdapterTest {

    @Mock private StringRedisTemplate redisTemplate;
    @Mock private ValueOperations<String, String> valueOperations;

    private RedisPasswordRecoveryCodeAdapter adapter;

    @BeforeEach
    void setUp() {
        adapter = new RedisPasswordRecoveryCodeAdapter(redisTemplate);
    }

    @Test
    void should_ExpireCounterAfterLongWindow_when_FirstAttempt() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.increment("password-recovery-attempts:ana@email.com")).thenReturn(1L);

        assertThat(adapter.incrementAttempts("ana@email.com")).isEqualTo(1);

        verify(redisTemplate).expire("password-recovery-attempts:ana@email.com", Duration.ofHours(1));
    }

    @Test
    void should_RestoreExpiry_when_CounterHasNoTtl() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.increment("password-recovery-attempts:ana@email.com")).thenReturn(4L);
        when(redisTemplate.getExpire("password-recovery-attempts:ana@email.com")).thenReturn(-1L);

        adapter.incrementAttempts("ana@email.com");

        // Falha entre INCR e EXPIRE deixaria o contador eterno e travaria o e-mail para sempre
        verify(redisTemplate).expire("password-recovery-attempts:ana@email.com", Duration.ofHours(1));
    }

    @Test
    void should_NotResetExpiry_when_NotTheFirstAttempt() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.increment("password-recovery-attempts:ana@email.com")).thenReturn(3L);
        when(redisTemplate.getExpire("password-recovery-attempts:ana@email.com")).thenReturn(1800L);

        assertThat(adapter.incrementAttempts("ana@email.com")).isEqualTo(3);

        verify(redisTemplate, never()).expire(any(String.class), any(Duration.class));
    }

    @Test
    void should_KeepAttempts_when_CodeIsDeleted() {
        adapter.delete("ana@email.com");

        verify(redisTemplate).delete("password-recovery:ana@email.com");
        verify(redisTemplate, never()).delete("password-recovery-attempts:ana@email.com");
    }

    @Test
    void should_KeepAttempts_when_NewCodeIsSaved() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);

        adapter.save("ana@email.com", "123456", Duration.ofMinutes(10));

        verify(valueOperations).set("password-recovery:ana@email.com", "123456", Duration.ofMinutes(10));
        // Pedir código novo não pode devolver as tentativas: o limite vale por e-mail
        verify(redisTemplate, never()).delete("password-recovery-attempts:ana@email.com");
    }

    @Test
    void should_ClearAttempts_when_AskedTo() {
        adapter.clearAttempts("ana@email.com");

        verify(redisTemplate).delete("password-recovery-attempts:ana@email.com");
    }
}
