package com.safralogic.backend.modules.user.application.service.user;

import java.time.Instant;
import java.util.Optional;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.user.application.exception.UserNotFoundException;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.modules.user.domain.port.identity.IdentityProviderPort;
import com.safralogic.backend.modules.user.domain.port.persistence.RemoteWipePort;
import com.safralogic.backend.modules.user.domain.port.persistence.UserExistencePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Limpeza remota de aparelho perdido (decisão D3 do estudo offline). O dono da conta marca o
 * pedido; o app o recebe na próxima conexão (wipe-status) e apaga o banco local. As sessões do
 * Keycloak, inclusive as offline, são revogadas para o aparelho perdido deixar de renovar acesso.
 *
 * <p>Só o próprio usuário: o id da rota é conferido contra o {@code sub} do token na borda, e a
 * consulta de status usa sempre o {@code sub} do token, nunca um id vindo do cliente.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RemoteWipeService {

    /** Resposta de wipe-status: há pedido mais novo que o instante informado? */
    public record Status(boolean wipeRequested, Instant requestedAt) {
    }

    private final UserExistencePort userExistencePort;
    private final RemoteWipePort remoteWipePort;
    private final IdentityProviderPort identityProviderPort;

    /** @return o instante gravado do pedido */
    public Instant request(String keycloakId) {
        if (!userExistencePort.existsByKeycloakId(keycloakId)) {
            throw new UserNotFoundException(UserErrorCode.USER_NOT_FOUND, "Usuário não encontrado", keycloakId);
        }
        Instant requestedAt = Instant.now();
        // O pedido é gravado ANTES de revogar as sessões: falhar na revogação não pode perder o pedido.
        remoteWipePort.request(keycloakId, requestedAt);
        boolean sessionsEnded = identityProviderPort.endAllSessions(keycloakId);
        // Auditoria: quem acionou (id opaco do Keycloak, o mesmo do token), o quê e quando. Sem e-mail,
        // nome, IP nem token.
        log.warn("AUDIT action=remote_wipe_requested actor={} target={} at={} sessionsEnded={}", keycloakId,
                keycloakId, requestedAt, sessionsEnded);
        return requestedAt;
    }

    /**
     * @param since instante do último envio ou limpeza do aparelho; nulo conta qualquer pedido
     */
    public Status status(String keycloakId, Instant since) {
        Optional<Instant> latest = remoteWipePort.latestRequest(keycloakId);
        boolean requested = latest.isPresent() && (since == null || latest.get().isAfter(since));
        return new Status(requested, latest.orElse(null));
    }
}
