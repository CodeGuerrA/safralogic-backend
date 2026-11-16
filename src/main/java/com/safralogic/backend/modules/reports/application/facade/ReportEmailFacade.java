package com.safralogic.backend.modules.reports.application.facade;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.reports.application.exception.ReportEmailInProgressException;
import com.safralogic.backend.modules.reports.application.exception.ReportEmailKeyReusedException;
import com.safralogic.backend.modules.reports.application.exception.ReportEmailRateLimitException;
import com.safralogic.backend.modules.reports.application.service.ReportEmailComposer;
import com.safralogic.backend.modules.reports.application.service.ReportEmailTargetResolver;
import com.safralogic.backend.modules.reports.domain.dto.RenderedReportEmail;
import com.safralogic.backend.modules.reports.domain.dto.ReportEmailDelivery;
import com.safralogic.backend.modules.reports.domain.dto.ReportEmailDraft;
import com.safralogic.backend.modules.reports.domain.dto.ReportEmailSender;
import com.safralogic.backend.modules.reports.domain.dto.ReportEmailTarget;
import com.safralogic.backend.modules.reports.domain.port.ReportEmailIdempotencyPort;
import com.safralogic.backend.modules.reports.domain.port.ReportEmailIdempotencyPort.Claim;
import com.safralogic.backend.modules.reports.domain.port.ReportEmailQuotaPort;
import com.safralogic.backend.modules.storage.domain.port.StorageReadPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Entrada do envio do relatório ao produtor por e-mail, para a borda HTTP. O destinatário nunca vem do cliente
 * (ver {@link ReportEmailTargetResolver}). O PDF é o que já foi gerado e arquivado: aqui ele só é lido do storage
 * e anexado. O envio é síncrono e sem nova tentativa no SMTP (repetir poderia duplicar o e-mail); a repetição
 * segura é pela chave de idempotência, que leva a impressão do corpo. Cota por usuário: {@link ReportEmailQuotaPort}.
 *
 * <p>Decisão: depois que o SMTP entregou, a chave nunca é solta. Se o Redis falhar ao guardar o resultado, a
 * chave segue como "em andamento" até expirar, e uma repetição recebe 409 em vez de mandar o e-mail de novo.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReportEmailFacade {

    private final ReportEmailTargetResolver targetResolver;
    private final ReportEmailComposer composer;
    private final StorageReadPort storageReadPort;
    private final ReportEmailQuotaPort quotaPort;
    private final ReportEmailIdempotencyPort idempotencyPort;

    public ReportEmailDraft draft(Long reportId, String userId) {
        ReportEmailTarget target = targetResolver.resolve(reportId, userId);
        return new ReportEmailDraft(target.recipientName(), target.recipientEmail(), target.report().getFileName(),
                target.attachmentSizeBytes(), target.farmName(), target.fieldName());
    }

    public RenderedReportEmail preview(Long reportId, String subject, String message, ReportEmailSender sender,
            String userId) {
        return composer.preview(targetResolver.resolve(reportId, userId), subject, message, sender, userId);
    }

    /**
     * @param idempotencyKey chave do cliente (pode ser nula): a mesma chave, do mesmo usuário, relatório e corpo,
     *                       devolve o resultado anterior sem reenviar; com outro corpo, 422; ainda enviando, 409
     */
    public ReportEmailDelivery send(Long reportId, String subject, String message, ReportEmailSender sender,
            String userId, String idempotencyKey) {
        ReportEmailTarget target = targetResolver.resolve(reportId, userId);
        String fingerprint = fingerprint(subject, message);
        if (idempotencyKey != null) {
            Claim claim = idempotencyPort.claim(userId, reportId, idempotencyKey, fingerprint);
            if (claim == Claim.DIFFERENT_REQUEST) {
                throw new ReportEmailKeyReusedException();
            }
            if (claim == Claim.ALREADY_SENT) {
                return idempotencyPort.previousResult(userId, reportId, idempotencyKey)
                        .orElseThrow(ReportEmailInProgressException::new);
            }
            if (claim == Claim.IN_PROGRESS) {
                throw new ReportEmailInProgressException();
            }
        }
        ReportEmailDelivery delivery;
        try {
            long waitSeconds = quotaPort.tryConsume(userId);
            if (waitSeconds > 0) {
                throw new ReportEmailRateLimitException(waitSeconds);
            }
            delivery = composer.send(target, subject, message, sender, userId, readPdf(target));
        } catch (RuntimeException e) {
            // Nada saiu: solta a chave para a pessoa poder tentar de novo.
            if (idempotencyKey != null) {
                idempotencyPort.release(userId, reportId, idempotencyKey);
            }
            throw e;
        }
        // Daqui em diante o e-mail já saiu: falha ao guardar o resultado não solta a chave nem derruba a resposta.
        if (idempotencyKey != null) {
            rememberResult(userId, reportId, idempotencyKey, fingerprint, delivery);
        }
        // Auditoria sem PII: quem enviou, qual relatório; o e-mail e o nome do produtor ficam de fora.
        log.info("Relatório {} enviado por e-mail ao produtor pelo usuário {}", reportId, userId);
        return delivery;
    }

    private void rememberResult(String userId, Long reportId, String key, String fingerprint,
            ReportEmailDelivery delivery) {
        try {
            idempotencyPort.complete(userId, reportId, key, fingerprint, delivery);
        } catch (RuntimeException e) {
            log.warn("E-mail do relatório {} enviado, mas o resultado da chave não foi guardado: {}", reportId,
                    e.getClass().getSimpleName());
        }
    }

    private byte[] readPdf(ReportEmailTarget target) {
        try (InputStream in = storageReadPort.getObject(target.report().getObjectKey())) {
            return in.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException("Falha ao ler o PDF do relatório " + target.report().getId(), e);
        }
    }

    /** A impressão do corpo (assunto e mensagem): a chave só vale para o mesmo texto. */
    static String fingerprint(String subject, String message) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update(String.valueOf(subject).getBytes(StandardCharsets.UTF_8));
            digest.update((byte) 0);
            digest.update(String.valueOf(message).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponível", e);
        }
    }
}
