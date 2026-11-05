package com.safralogic.backend.modules.user.infrastructure.external.redis.adapter;

import java.time.Duration;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.user.application.exception.UserBusinessException;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.modules.user.domain.port.auth.PasswordRecoveryCodePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Adaptador de infraestrutura para acessar o Redis.
 * O Redis funciona como um banco de dados em memória, muito rápido, usado como
 * cache e para armazenar dados temporários.
 * Neste caso específico, é utilizado para guardar os códigos de recuperação de
 * senha.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RedisPasswordRecoveryCodeAdapter implements PasswordRecoveryCodePort {

    // O StringRedisTemplate é a classe do Spring utilizada para facilitar a
    // comunicação com o servidor Redis.
    // Ele é focado em manipular chaves e valores do tipo texto (String).
    private final StringRedisTemplate redisTemplate;

    // Define um prefixo padrão. No Redis, agrupamos chaves logicamente usando ":"
    // Exemplo de chave resultante: "password-recovery:joao@email.com"
    private static final String KEY_PREFIX = "password-recovery:";

    // Contador de tentativas por e-mail, independente do código: pedir código novo não
    // devolve tentativas. Janela fixa de 1 hora, que só o acerto ou o TTL encerram.
    private static final String ATTEMPTS_KEY_PREFIX = "password-recovery-attempts:";
    private static final Duration ATTEMPTS_WINDOW = Duration.ofHours(1);

    /**
     * Salva o código de recuperação de senha no Redis.
     *
     * @param email o email do usuário que serve como identificador único na chave.
     * @param code  o código gerado que precisa ser guardado.
     * @param ttl   (Time-to-Live) o limite de tempo até o Redis apagar essa chave
     *              automaticamente.
     */
    @Override
    public void save(String email, String code, Duration ttl) {
        try {
            // Montagem da chave única para aquele email específico
            String key = KEY_PREFIX + email;

            // opsForValue() fornece os comandos básicos para chaves/valores simples.
            // O set(key, value, timeout) guarda o código e diz ao Redis para apagar sozinho
            // após o tempo (ttl).
            redisTemplate.opsForValue().set(key, code, ttl);

            log.debug("Código de recuperação salvo no Redis para: {}", email);
        } catch (Exception e) {
            log.error("Erro ao salvar código de recuperação no Redis para: {}", email, e);
            throw new UserBusinessException(UserErrorCode.USER_UPDATE_FAILED,
                    "Erro ao salvar código de recuperação no Redis", email, e);
        }
    }

    /**
     * Busca o código de recuperação que ainda está guardado no Redis para
     * determinado e-mail.
     *
     * @param email e-mail do usuário utilizado como parte da busca.
     * @return o código de recuperação, ou null se já tiver expirado e sido apagado
     *         pelo próprio Redis.
     */
    @Override
    public String get(String email) {
        try {
            // Remonta a mesma chave que deve ter sido usada no save()
            String key = KEY_PREFIX + email;

            // Busca e retorna o valor atrelado àquela chave
            return redisTemplate.opsForValue().get(key);
        } catch (Exception e) {
            log.error("Erro ao buscar código de recuperação no Redis para: {}", email, e);
            throw new UserBusinessException(UserErrorCode.USER_UPDATE_FAILED,
                    "Erro ao buscar código de recuperação no Redis", email, e);
        }
    }

    /**
     * INCR é atômico no Redis: duas tentativas simultâneas nunca leem o mesmo valor.
     * A janela começa na primeira tentativa. Se o contador existir sem TTL (queda entre
     * o INCR e o EXPIRE), o TTL é restaurado para o e-mail não ficar travado para sempre.
     */
    @Override
    public int incrementAttempts(String email) {
        try {
            String attemptsKey = ATTEMPTS_KEY_PREFIX + email;
            Long attempts = redisTemplate.opsForValue().increment(attemptsKey);
            if (attempts == null) {
                throw new IllegalStateException("Redis não devolveu o contador de tentativas");
            }
            if (attempts == 1L || hasNoExpiry(attemptsKey)) {
                redisTemplate.expire(attemptsKey, ATTEMPTS_WINDOW);
            }
            return attempts.intValue();
        } catch (Exception e) {
            log.error("Erro ao contar tentativa de recuperação no Redis para: {}", email, e);
            throw new UserBusinessException(UserErrorCode.USER_UPDATE_FAILED,
                    "Erro ao contar tentativa de recuperação no Redis", email, e);
        }
    }

    private boolean hasNoExpiry(String key) {
        Long ttlSeconds = redisTemplate.getExpire(key);
        return ttlSeconds != null && ttlSeconds < 0;
    }

    @Override
    public void clearAttempts(String email) {
        try {
            redisTemplate.delete(ATTEMPTS_KEY_PREFIX + email);
        } catch (Exception e) {
            log.error("Erro ao zerar tentativas de recuperação no Redis para: {}", email, e);
            throw new UserBusinessException(UserErrorCode.USER_UPDATE_FAILED,
                    "Erro ao zerar tentativas de recuperação no Redis", email, e);
        }
    }

    /**
     * Remove manualmente a chave do código de recuperação no Redis antes mesmo que
     * seu tempo acabe.
     * Normalmente chamado assim que o usuário digita o código correto, evitando
     * reuso num ataque.
     */
    @Override
    public void delete(String email) {
        try {
            String key = KEY_PREFIX + email;

            // Executa o comando explícito de apagar a chave no banco do Redis
            redisTemplate.delete(key);

            log.debug("Código de recuperação removido do Redis para: {}", email);
        } catch (Exception e) {
            log.error("Erro ao remover código de recuperação do Redis para: {}", email, e);
            throw new UserBusinessException(UserErrorCode.USER_UPDATE_FAILED,
                    "Erro ao remover código de recuperação no Redis", email, e);
        }
    }
}
