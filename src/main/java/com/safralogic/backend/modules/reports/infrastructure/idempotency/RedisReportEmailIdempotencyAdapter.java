package com.safralogic.backend.modules.reports.infrastructure.idempotency;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.safralogic.backend.modules.reports.domain.dto.ReportEmailDelivery;
import com.safralogic.backend.modules.reports.domain.port.ReportEmailIdempotencyPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Guarda a chave no Redis. O valor é {@code P:<impressão>} enquanto o envio está em andamento (2 minutos, mais
 * que os 30 s do SMTP) e {@code D:<impressão>:<resultado em JSON>} depois, por 24 horas. A chave inclui o usuário
 * e o relatório, então a mesma chave de outro usuário ou de outro relatório não colide.
 *
 * <p>Assumir a chave é um script Lua: ler o valor e gravar o marcador num passo só, sem janela entre o
 * {@code SET NX} e o {@code GET} (a chave podia expirar no meio, ou ser concluída por outro pedido).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RedisReportEmailIdempotencyAdapter implements ReportEmailIdempotencyPort {

    private static final String PREFIX = "report-email:idempotency:";
    private static final String PENDING_MARK = "P:";
    private static final String DONE_MARK = "D:";
    private static final Duration PENDING_TTL = Duration.ofMinutes(2);
    private static final Duration RESULT_TTL = Duration.ofHours(24);

    /** Sem valor na chave, grava o marcador e devolve nulo; com valor, devolve o que já está lá. */
    private static final RedisScript<String> CLAIM = new DefaultRedisScript<>("""
            local current = redis.call('GET', KEYS[1])
            if not current then
              redis.call('SET', KEYS[1], ARGV[1], 'PX', ARGV[2])
              return false
            end
            return current
            """, String.class);

    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;

    @Override
    public Claim claim(String userId, Long reportId, String key, String fingerprint) {
        String current = redis.execute(CLAIM, List.of(redisKey(userId, reportId, key)),
                PENDING_MARK + fingerprint, String.valueOf(PENDING_TTL.toMillis()));
        if (current == null) {
            return Claim.STARTED;
        }
        String stored = current.substring(PENDING_MARK.length(), fingerprintEnd(current));
        if (!stored.equals(fingerprint)) {
            return Claim.DIFFERENT_REQUEST;
        }
        return current.startsWith(PENDING_MARK) ? Claim.IN_PROGRESS : Claim.ALREADY_SENT;
    }

    @Override
    public Optional<ReportEmailDelivery> previousResult(String userId, Long reportId, String key) {
        String value = redis.opsForValue().get(redisKey(userId, reportId, key));
        if (value == null || !value.startsWith(DONE_MARK)) {
            return Optional.empty();
        }
        try {
            return Optional.of(objectMapper.readValue(value.substring(fingerprintEnd(value) + 1),
                    ReportEmailDelivery.class));
        } catch (JsonProcessingException e) {
            log.warn("Resultado da chave de idempotência ilegível: {}", e.getClass().getSimpleName());
            return Optional.empty();
        }
    }

    @Override
    public void complete(String userId, Long reportId, String key, String fingerprint,
            ReportEmailDelivery delivery) {
        try {
            redis.opsForValue().set(redisKey(userId, reportId, key),
                    DONE_MARK + fingerprint + ":" + objectMapper.writeValueAsString(delivery), RESULT_TTL);
        } catch (JsonProcessingException e) {
            // O e-mail já saiu; sem o resultado guardado, a chave segue como "em andamento" até expirar (2 minutos).
            log.warn("Não foi possível guardar o resultado da chave de idempotência: {}",
                    e.getClass().getSimpleName());
        }
    }

    @Override
    public void release(String userId, Long reportId, String key) {
        redis.delete(redisKey(userId, reportId, key));
    }

    /** Onde termina a impressão no valor guardado: depois do marcador de 2 caracteres, até o próximo ':' (ou o fim). */
    private static int fingerprintEnd(String value) {
        int colon = value.indexOf(':', PENDING_MARK.length());
        return colon < 0 ? value.length() : colon;
    }

    private static String redisKey(String userId, Long reportId, String key) {
        return PREFIX + userId + ":" + reportId + ":" + key;
    }
}
