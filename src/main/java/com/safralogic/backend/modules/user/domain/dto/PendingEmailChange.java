package com.safralogic.backend.modules.user.domain.dto;

import java.time.Instant;

/**
 * Troca de e-mail pedida e ainda não concluída. O e-mail antigo continua valendo até que os DOIS
 * endereços confirmem (OWASP, conta sem MFA: dois e-mails de confirmação). Guarda só o hash dos
 * três links, nunca o texto deles.
 *
 * @param userId             ID do usuário no provedor de identidade
 * @param newEmail           endereço novo, já normalizado
 * @param newConfirmHash     hash (SHA-256) do token de confirmação enviado ao endereço NOVO
 * @param currentConfirmHash hash (SHA-256) do token de confirmação enviado ao endereço ATUAL
 * @param cancelHash         hash (SHA-256) do token "não fui eu", enviado ao endereço ATUAL
 * @param expiresAt          instante em que os links deixam de valer
 * @param newConfirmed       o dono do endereço novo já confirmou
 * @param currentConfirmed   o dono do endereço atual já confirmou
 */
public record PendingEmailChange(
        String userId,
        String newEmail,
        String newConfirmHash,
        String currentConfirmHash,
        String cancelHash,
        Instant expiresAt,
        boolean newConfirmed,
        boolean currentConfirmed) {

    /** Troca recém-pedida: nenhum dos dois endereços confirmou ainda. */
    public static PendingEmailChange requested(String userId, String newEmail, String newConfirmHash,
            String currentConfirmHash, String cancelHash, Instant expiresAt) {
        return new PendingEmailChange(userId, newEmail, newConfirmHash, currentConfirmHash, cancelHash,
                expiresAt, false, false);
    }

    /** A mesma troca com o link do lado informado de novo por usar (para tentar outra vez após falha técnica). */
    public PendingEmailChange withUnconfirmed(EmailChangeSide side) {
        return side == EmailChangeSide.NEW
                ? new PendingEmailChange(userId, newEmail, newConfirmHash, currentConfirmHash, cancelHash,
                        expiresAt, false, currentConfirmed)
                : new PendingEmailChange(userId, newEmail, newConfirmHash, currentConfirmHash, cancelHash,
                        expiresAt, newConfirmed, false);
    }
}
