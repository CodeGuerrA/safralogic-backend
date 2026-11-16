package com.safralogic.backend.modules.user.infrastructure.external.redis.adapter;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.user.domain.dto.EmailChangeProgress;
import com.safralogic.backend.modules.user.domain.dto.EmailChangeProgress.Outcome;
import com.safralogic.backend.modules.user.domain.dto.EmailChangeSide;
import com.safralogic.backend.modules.user.domain.dto.PendingEmailChange;
import com.safralogic.backend.modules.user.domain.port.emailchange.EmailChangePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Troca de e-mail pendente no Redis, com o prazo no próprio TTL. Cinco chaves por troca:
 * <ul>
 *   <li>{@code email-change:user:<userId>} (hash): novo e-mail, hash dos três links, vencimento e quem já confirmou;</li>
 *   <li>{@code email-change:confirm-new:<hash>}, {@code email-change:confirm-current:<hash>} e
 *       {@code email-change:cancel:<hash>}: o dono de cada link.</li>
 * </ul>
 * O link é achado pelo hash; o texto do link nunca é gravado. Confirmar e cancelar são scripts Lua:
 * o Redis executa cada script inteiro sem intercalar outro comando, então o gasto do link, a marca de
 * "este lado confirmou" e a retirada da troca são uma operação só. Quem apaga a chave {@code user} vence:
 * um cancelamento que chega junto da segunda confirmação ou conclui a troca ou a desfaz, nunca os dois.
 * Os scripts montam os nomes das outras chaves a partir dos hashes guardados (prefixos em ARGV), o que
 * pede Redis de um nó só, como o do projeto (num cluster, as chaves teriam de usar hash tag).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RedisEmailChangeAdapter implements EmailChangePort {

    static final String USER_KEY = "email-change:user:";
    static final String CONFIRM_NEW_KEY = "email-change:confirm-new:";
    static final String CONFIRM_CURRENT_KEY = "email-change:confirm-current:";
    static final String CANCEL_KEY = "email-change:cancel:";

    private static final String F_EMAIL = "email";
    private static final String F_NEW_HASH = "newHash";
    private static final String F_CURRENT_HASH = "currentHash";
    private static final String F_CANCEL_HASH = "cancelHash";
    private static final String F_EXPIRES = "expires";
    private static final String F_NEW_DONE = "newDone";
    private static final String F_CURRENT_DONE = "currentDone";

    /**
     * KEYS[1]=confirm-new:hash, KEYS[2]=confirm-current:hash; ARGV: hash, prefixos user/confirm-new/confirm-current/cancel.
     * Resposta: [status, lado, userId, email, newHash, currentHash, cancelHash, expires, newDone, currentDone].
     */
    static final String CONFIRM_SCRIPT = """
            local side = 'NEW'
            local userId = redis.call('GETDEL', KEYS[1])
            if not userId then
              side = 'CURRENT'
              userId = redis.call('GETDEL', KEYS[2])
            end
            if not userId then return {'INVALID'} end
            local userKey = ARGV[2] .. userId
            local f = redis.call('HMGET', userKey, 'email', 'newHash', 'currentHash', 'cancelHash', 'expires', 'newDone', 'currentDone')
            if not f[1] then return {'INVALID'} end
            local own = f[3]
            if side == 'NEW' then own = f[2] end
            if own ~= ARGV[1] then return {'INVALID'} end
            if side == 'NEW' then f[6] = '1' else f[7] = '1' end
            if f[6] == '1' and f[7] == '1' then
              redis.call('DEL', userKey, ARGV[3] .. f[2], ARGV[4] .. f[3], ARGV[5] .. f[4])
              return {'COMPLETED', side, userId, f[1], f[2], f[3], f[4], f[5], f[6], f[7]}
            end
            if side == 'NEW' then redis.call('HSET', userKey, 'newDone', '1') else redis.call('HSET', userKey, 'currentDone', '1') end
            return {'WAITING_OTHER', side, userId, f[1], f[2], f[3], f[4], f[5], f[6], f[7]}
            """;

    /** KEYS[1]=cancel:hash; ARGV: hash, prefixos user/confirm-new/confirm-current. Resposta vazia se o link não vale. */
    static final String CANCEL_SCRIPT = """
            local userId = redis.call('GETDEL', KEYS[1])
            if not userId then return {} end
            local userKey = ARGV[2] .. userId
            local f = redis.call('HMGET', userKey, 'email', 'newHash', 'currentHash', 'cancelHash', 'expires', 'newDone', 'currentDone')
            if not f[1] or f[4] ~= ARGV[1] then return {} end
            redis.call('DEL', userKey, ARGV[3] .. f[2], ARGV[4] .. f[3])
            return {userId, f[1], f[2], f[3], f[4], f[5], f[6], f[7]}
            """;

    @SuppressWarnings("rawtypes")
    private static final RedisScript<List> CONFIRM = new DefaultRedisScript<>(CONFIRM_SCRIPT, List.class);
    @SuppressWarnings("rawtypes")
    private static final RedisScript<List> CANCEL = new DefaultRedisScript<>(CANCEL_SCRIPT, List.class);

    private final StringRedisTemplate redisTemplate;

    @Override
    public void save(PendingEmailChange pending, Duration validity) {
        // Pedir de novo invalida os links do pedido anterior
        discard(pending.userId());
        write(pending, validity);
    }

    @Override
    public void restore(PendingEmailChange pending, Duration remaining) {
        if (remaining.isZero() || remaining.isNegative()) {
            return;
        }
        if (Boolean.TRUE.equals(redisTemplate.hasKey(USER_KEY + pending.userId()))) {
            log.info("Troca de e-mail não restaurada: já há um pedido mais novo, userId={}", pending.userId());
            return;
        }
        write(pending, remaining);
    }

    @Override
    public Optional<PendingEmailChange> findByUser(String userId) {
        Map<Object, Object> fields = redisTemplate.opsForHash().entries(USER_KEY + userId);
        if (fields.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new PendingEmailChange(userId,
                (String) fields.get(F_EMAIL), (String) fields.get(F_NEW_HASH),
                (String) fields.get(F_CURRENT_HASH), (String) fields.get(F_CANCEL_HASH),
                Instant.ofEpochSecond(Long.parseLong((String) fields.get(F_EXPIRES))),
                "1".equals(fields.get(F_NEW_DONE)), "1".equals(fields.get(F_CURRENT_DONE))));
    }

    @Override
    public EmailChangeProgress confirm(String tokenHash) {
        List<?> reply = redisTemplate.execute(CONFIRM,
                List.of(CONFIRM_NEW_KEY + tokenHash, CONFIRM_CURRENT_KEY + tokenHash),
                tokenHash, USER_KEY, CONFIRM_NEW_KEY, CONFIRM_CURRENT_KEY, CANCEL_KEY);
        if (reply == null || reply.size() < 10 || "INVALID".equals(reply.get(0))) {
            return EmailChangeProgress.invalid();
        }
        return new EmailChangeProgress(
                Outcome.valueOf((String) reply.get(0)),
                EmailChangeSide.valueOf((String) reply.get(1)),
                fromReply(reply, 2));
    }

    @Override
    public Optional<PendingEmailChange> cancel(String cancelHash) {
        List<?> reply = redisTemplate.execute(CANCEL, List.of(CANCEL_KEY + cancelHash),
                cancelHash, USER_KEY, CONFIRM_NEW_KEY, CONFIRM_CURRENT_KEY);
        if (reply == null || reply.size() < 8) {
            return Optional.empty();
        }
        return Optional.of(fromReply(reply, 0));
    }

    @Override
    public void discard(String userId) {
        findByUser(userId).ifPresent(pending -> {
            redisTemplate.delete(CONFIRM_NEW_KEY + pending.newConfirmHash());
            redisTemplate.delete(CONFIRM_CURRENT_KEY + pending.currentConfirmHash());
            redisTemplate.delete(CANCEL_KEY + pending.cancelHash());
        });
        redisTemplate.delete(USER_KEY + userId);
    }

    /** Grava a troca e os links que ainda valem: o link de quem já confirmou não volta. */
    private void write(PendingEmailChange pending, Duration validity) {
        String userKey = USER_KEY + pending.userId();
        Map<String, String> fields = new HashMap<>();
        fields.put(F_EMAIL, pending.newEmail());
        fields.put(F_NEW_HASH, pending.newConfirmHash());
        fields.put(F_CURRENT_HASH, pending.currentConfirmHash());
        fields.put(F_CANCEL_HASH, pending.cancelHash());
        fields.put(F_EXPIRES, String.valueOf(pending.expiresAt().getEpochSecond()));
        fields.put(F_NEW_DONE, pending.newConfirmed() ? "1" : "0");
        fields.put(F_CURRENT_DONE, pending.currentConfirmed() ? "1" : "0");
        redisTemplate.opsForHash().putAll(userKey, fields);
        redisTemplate.expire(userKey, validity);

        if (!pending.newConfirmed()) {
            redisTemplate.opsForValue().set(CONFIRM_NEW_KEY + pending.newConfirmHash(), pending.userId(), validity);
        }
        if (!pending.currentConfirmed()) {
            redisTemplate.opsForValue().set(CONFIRM_CURRENT_KEY + pending.currentConfirmHash(), pending.userId(), validity);
        }
        redisTemplate.opsForValue().set(CANCEL_KEY + pending.cancelHash(), pending.userId(), validity);
    }

    /** Lê [userId, email, newHash, currentHash, cancelHash, expires, newDone, currentDone] a partir de {@code from}. */
    private static PendingEmailChange fromReply(List<?> reply, int from) {
        return new PendingEmailChange(
                (String) reply.get(from),
                (String) reply.get(from + 1), (String) reply.get(from + 2),
                (String) reply.get(from + 3), (String) reply.get(from + 4),
                Instant.ofEpochSecond(Long.parseLong((String) reply.get(from + 5))),
                "1".equals(reply.get(from + 6)), "1".equals(reply.get(from + 7)));
    }
}
