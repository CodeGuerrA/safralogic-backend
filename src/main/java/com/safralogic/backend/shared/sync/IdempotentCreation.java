package com.safralogic.backend.shared.sync;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

import lombok.extern.slf4j.Slf4j;

/**
 * Criação idempotente por (dono, clientRequestId), o mesmo desenho da visita e da operação.
 *
 * <p>Quem chama NÃO pode estar dentro de uma transação: quem perde a corrida precisa da transação do
 * save já desfeita para reler o registro (no Postgres, a transação abortada recusa a releitura, 25P02).
 * A constraint única é a barreira real; a busca prévia só poupa o trabalho do caso comum.
 */
@Slf4j
public final class IdempotentCreation {

    private IdempotentCreation() {
    }

    /**
     * @param clientRequestId chave do envio; nula = criação comum, sem busca
     * @param findExisting    busca do registro já criado, sempre do dono autenticado
     * @param sameTarget      o registro encontrado é do mesmo alvo (mesmo talhão, mesma fazenda...)?
     * @param create          cria; lança {@link DuplicateClientRequestException} se a constraint barrar
     */
    public static <T> ClientRequestResult<T> run(UUID clientRequestId, Supplier<Optional<T>> findExisting,
            Predicate<T> sameTarget, Supplier<T> create) {
        return run(clientRequestId, findExisting, sameTarget, create, ClientRequestConflictException::new);
    }

    /**
     * Como {@link #run(UUID, Supplier, Predicate, Supplier)}, com a exceção de conflito (409) do próprio módulo
     * quando o contrato dele já publica um código de erro para isso (visita e operação).
     *
     * @param conflict recebe o clientRequestId e devolve a exceção que responde 409
     */
    public static <T> ClientRequestResult<T> run(UUID clientRequestId, Supplier<Optional<T>> findExisting,
            Predicate<T> sameTarget, Supplier<T> create, Function<UUID, ? extends RuntimeException> conflict) {
        if (clientRequestId == null) {
            return new ClientRequestResult<>(create.get(), true);
        }
        Optional<T> already = findExisting.get();
        if (already.isPresent()) {
            return replay(already.get(), sameTarget, clientRequestId, conflict);
        }
        try {
            return new ClientRequestResult<>(create.get(), true);
        } catch (DuplicateClientRequestException raceLost) {
            log.info("Envio simultâneo com o mesmo clientRequestId: relendo o registro existente");
            return findExisting.get()
                    .map(existing -> replay(existing, sameTarget, clientRequestId, conflict))
                    .orElseThrow(() -> conflict.apply(clientRequestId));
        } catch (RuntimeException failure) {
            // Perdeu a corrida de outro jeito (validador de e-mail ou documento viu a linha do vencedor):
            // se a chave já tem registro, o reenvio é um replay e não um erro.
            Optional<T> winner = findExisting.get();
            if (winner.isPresent()) {
                log.info("Falha na criação, mas a chave já tem registro: devolvendo o existente");
                return replay(winner.get(), sameTarget, clientRequestId, conflict);
            }
            throw failure;
        }
    }

    private static <T> ClientRequestResult<T> replay(T existing, Predicate<T> sameTarget, UUID clientRequestId,
            Function<UUID, ? extends RuntimeException> conflict) {
        if (!sameTarget.test(existing)) {
            throw conflict.apply(clientRequestId);
        }
        return new ClientRequestResult<>(existing, false);
    }

    /**
     * Para quem relê o registro por conta própria (corrida perdida, reenvio antes de gerar): o registro da
     * chave precisa ser do mesmo alvo, senão a chave já foi gasta por outro e a resposta é 409.
     */
    public static <T> T requireSameTarget(T existing, Predicate<T> sameTarget, UUID clientRequestId) {
        if (!sameTarget.test(existing)) {
            throw new ClientRequestConflictException(clientRequestId);
        }
        return existing;
    }
}
