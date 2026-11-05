package com.safralogic.backend.modules.user.application.service.user;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.user.application.exception.UserNotFoundException;
import com.safralogic.backend.modules.user.application.service.auth.UnverifiedTokenClaims;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.modules.user.domain.port.identity.IdentityProviderPort;
import com.safralogic.backend.modules.user.domain.port.persistence.RemoteWipePort;
import com.safralogic.backend.modules.user.domain.port.persistence.UserExistencePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Limpeza remota de aparelho perdido (decisão D3 do estudo offline). O dono da conta marca o pedido e
 * as sessões do Keycloak, inclusive as offline, são revogadas. O aviso chega ao aparelho pelo
 * {@code /auth/refresh-token}: refresh token emitido ANTES do pedido é recusado com
 * REMOTE_WIPE_REQUESTED. Nenhuma decisão vem do relógio do aparelho.
 *
 * <p>Fuso: tudo em {@link Instant} (UTC). {@code requested_at} é gravado como instante
 * (timestamp with time zone) e {@code iat} é época em segundos; comparam-se instantes, sem fuso de
 * parede no meio (princípio time-and-timezones, item 1).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RemoteWipeService {

    /** @param sessionsRevoked se o Keycloak confirmou o encerramento das sessões */
    public record Result(Instant requestedAt, boolean sessionsRevoked) {
    }

    private final UserExistencePort userExistencePort;
    private final RemoteWipePort remoteWipePort;
    private final IdentityProviderPort identityProviderPort;

    /** Repetir é seguro: só renova a data, e revogar sessões de novo é inofensivo. */
    public Result request(String keycloakId) {
        if (!userExistencePort.existsByKeycloakId(keycloakId)) {
            throw new UserNotFoundException(UserErrorCode.USER_NOT_FOUND, "Usuário não encontrado", keycloakId);
        }
        Instant requestedAt = Instant.now();
        // O pedido é gravado ANTES de revogar as sessões: falhar na revogação não pode perder o pedido, e
        // mesmo sem a revogação o refresh antigo já é recusado pela comparação com o iat.
        remoteWipePort.request(keycloakId, requestedAt);
        boolean sessionsRevoked = identityProviderPort.endAllSessions(keycloakId);
        if (!sessionsRevoked) {
            log.error("AUDIT remote_wipe_sessions_not_revoked actor={}", keycloakId);
        }
        // Auditoria: quem acionou (id opaco do Keycloak, o mesmo do token), o quê e quando. Sem e-mail,
        // nome, IP nem token.
        log.warn("AUDIT action=remote_wipe_requested actor={} target={} at={} sessionsRevoked={}", keycloakId,
                keycloakId, requestedAt, sessionsRevoked);
        return new Result(requestedAt, sessionsRevoked);
    }

    /**
     * O refresh token foi emitido antes de um pedido de limpeza desta conta? Falha de leitura do token
     * devolve falso (segue o fluxo atual). Conta sem pedido custa uma consulta pela chave primária.
     *
     * <p>Tolerância de 1 s: {@code iat} vem em segundos inteiros, então o pedido é truncado ao segundo
     * antes de comparar; um login no mesmo segundo do pedido não é barrado por engano.
     */
    public boolean blocksRefresh(String refreshToken) {
        return UnverifiedTokenClaims.read(refreshToken)
                .flatMap(claims -> remoteWipePort.latestRequest(claims.subject())
                        .map(requestedAt -> requestedAt.truncatedTo(ChronoUnit.SECONDS).isAfter(claims.issuedAt())))
                .orElse(false);
    }
}
