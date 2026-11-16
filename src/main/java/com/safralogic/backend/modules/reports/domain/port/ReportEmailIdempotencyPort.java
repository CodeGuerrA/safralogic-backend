package com.safralogic.backend.modules.reports.domain.port;

import java.util.Optional;

import com.safralogic.backend.modules.reports.domain.dto.ReportEmailDelivery;

/**
 * Chave de idempotência do envio: a mesma chave, do mesmo usuário e do mesmo relatório, com o mesmo corpo, em
 * até 24 horas, devolve o resultado anterior sem mandar o e-mail de novo. O envio é síncrono e sem nova
 * tentativa no SMTP, então é esta chave que protege o clique repetido e a repetição do cliente depois de um
 * tempo esgotado.
 *
 * <p>O corpo entra pela impressão ({@code fingerprint}): a mesma chave com outro corpo é um pedido diferente e
 * não pode receber o resultado do primeiro (rascunho IETF "The Idempotency-Key HTTP Header Field", seção 2.7:
 * 422 para outro corpo, 409 para o primeiro ainda em andamento).
 */
public interface ReportEmailIdempotencyPort {

    enum Claim {
        /** Primeira vez: pode enviar. */
        STARTED,
        /** Já enviado com este corpo: use {@link #previousResult}. */
        ALREADY_SENT,
        /** Outro pedido com a mesma chave e o mesmo corpo ainda está enviando. */
        IN_PROGRESS,
        /** A chave já foi usada com outro corpo. */
        DIFFERENT_REQUEST
    }

    /** Assume a chave de forma atômica: de dois pedidos ao mesmo tempo, só um recebe {@link Claim#STARTED}. */
    Claim claim(String userId, Long reportId, String key, String fingerprint);

    Optional<ReportEmailDelivery> previousResult(String userId, Long reportId, String key);

    void complete(String userId, Long reportId, String key, String fingerprint, ReportEmailDelivery delivery);

    /** Solta a chave quando o envio falhou, para a pessoa poder tentar de novo. */
    void release(String userId, Long reportId, String key);
}
