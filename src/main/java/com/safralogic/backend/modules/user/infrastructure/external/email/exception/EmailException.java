package com.safralogic.backend.modules.user.infrastructure.external.email.exception;

import com.safralogic.backend.shared.exception.BusinessException;

import org.springframework.http.HttpStatus;

import lombok.Getter;

/**
 * Classe base abstrata para todas as excecoes relacionadas ao envio de email.
 *
 * <p>Estende {@link BusinessException} adicionando o campo {@code recipientEmail}
 * como metadado, permitindo rastrear qual destinatario causou a falha.</p>
 *
 * <p>Subclasses concretas:</p>
 * <ul>
 *   <li>{@link EmailSendException} - falha no envio via SMTP</li>
 *   <li>{@link EmailTemplateException} - falha no processamento do template Thymeleaf</li>
 * </ul>
 *
 * @see EmailErrorCode
 * @see BusinessException
 */
@Getter
public abstract class EmailException extends BusinessException {

    private final String recipientEmail;

    /**
     * Construtor sem causa raiz.
     *
     * @param errorCode      codigo de erro do {@link EmailErrorCode}
     * @param message        mensagem descritiva do erro
     * @param httpStatus     status HTTP retornado na resposta da API
     * @param recipientEmail email do destinatario que causou a falha (pode ser null)
     */
    protected EmailException(String errorCode, String message, HttpStatus httpStatus,
            String recipientEmail) {
        super(errorCode, message, httpStatus);
        this.recipientEmail = recipientEmail;
        if (recipientEmail != null) {
            addMetadata("recipientEmail", recipientEmail);
        }
    }

    /**
     * Construtor com causa raiz para encadeamento de excecoes.
     *
     * @param errorCode      codigo de erro do {@link EmailErrorCode}
     * @param message        mensagem descritiva do erro
     * @param httpStatus     status HTTP retornado na resposta da API
     * @param recipientEmail email do destinatario que causou a falha (pode ser null)
     * @param cause          excecao original que causou a falha
     */
    protected EmailException(String errorCode, String message, HttpStatus httpStatus,
            String recipientEmail, Throwable cause) {
        super(errorCode, message, cause, httpStatus);
        this.recipientEmail = recipientEmail;
        if (recipientEmail != null) {
            addMetadata("recipientEmail", recipientEmail);
        }
    }

}
