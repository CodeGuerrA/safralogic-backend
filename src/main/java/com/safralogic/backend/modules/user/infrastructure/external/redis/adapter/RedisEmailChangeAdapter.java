package com.safralogic.backend.modules.user.infrastructure.external.redis.adapter;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.function.Predicate;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.user.domain.dto.PendingEmailChange;
import com.safralogic.backend.modules.user.domain.port.emailchange.EmailChangePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Troca de e-mail pendente no Redis, com o prazo no próprio TTL. Três chaves por troca:
 * <ul>
 *   <li>{@code email-change:user:<userId>}: a troca (novo e-mail, hash dos dois links, vencimento);</li>
 *   <li>{@code email-change:confirm:<hash>} e {@code email-change:cancel:<hash>}: o dono do link.</li>
 * </ul>
 * O link é achado pelo hash; o texto do link nunca é gravado. O gasto do link é um GETDEL, atômico
 * no Redis: dois cliques simultâneos nunca passam os dois. O valor usa "\n" como separador, que um
 * e-mail validado não contém.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RedisEmailChangeAdapter implements EmailChangePort {

    private static final String USER_KEY = "email-change:user:";
    private static final String CONFIRM_KEY = "email-change:confirm:";
    private static final String CANCEL_KEY = "email-change:cancel:";
    private static final String SEPARATOR = "\n";

    private final StringRedisTemplate redisTemplate;

    @Override
    public void save(PendingEmailChange pending, Duration validity) {
        // Pedir de novo invalida os links do pedido anterior
        discard(pending.userId());

        redisTemplate.opsForValue().set(USER_KEY + pending.userId(), serialize(pending), validity);
        redisTemplate.opsForValue().set(CONFIRM_KEY + pending.confirmHash(), pending.userId(), validity);
        redisTemplate.opsForValue().set(CANCEL_KEY + pending.cancelHash(), pending.userId(), validity);
    }

    @Override
    public Optional<PendingEmailChange> findByUser(String userId) {
        return Optional.ofNullable(redisTemplate.opsForValue().get(USER_KEY + userId))
                .map(value -> deserialize(userId, value));
    }

    @Override
    public Optional<PendingEmailChange> consumeByConfirmHash(String confirmHash) {
        return consume(CONFIRM_KEY + confirmHash, pending -> pending.confirmHash().equals(confirmHash));
    }

    @Override
    public Optional<PendingEmailChange> consumeByCancelHash(String cancelHash) {
        return consume(CANCEL_KEY + cancelHash, pending -> pending.cancelHash().equals(cancelHash));
    }

    @Override
    public void discard(String userId) {
        findByUser(userId).ifPresent(pending -> {
            redisTemplate.delete(CONFIRM_KEY + pending.confirmHash());
            redisTemplate.delete(CANCEL_KEY + pending.cancelHash());
        });
        redisTemplate.delete(USER_KEY + userId);
    }

    private Optional<PendingEmailChange> consume(String tokenKey, Predicate<PendingEmailChange> ownsToken) {
        // GETDEL: ler e apagar numa operação só é o que torna o link de uso único
        String userId = redisTemplate.opsForValue().getAndDelete(tokenKey);
        if (userId == null) {
            return Optional.empty();
        }
        // Só apaga a troca se o link é mesmo o dela: link velho nunca derruba o pedido mais novo
        Optional<PendingEmailChange> pending = findByUser(userId).filter(ownsToken);
        pending.ifPresent(found -> discard(found.userId()));
        return pending;
    }

    private static String serialize(PendingEmailChange pending) {
        return String.join(SEPARATOR,
                pending.newEmail(), pending.confirmHash(), pending.cancelHash(),
                String.valueOf(pending.expiresAt().getEpochSecond()));
    }

    private static PendingEmailChange deserialize(String userId, String value) {
        String[] parts = value.split(SEPARATOR, -1);
        return new PendingEmailChange(userId, parts[0], parts[1], parts[2],
                Instant.ofEpochSecond(Long.parseLong(parts[3])));
    }
}
