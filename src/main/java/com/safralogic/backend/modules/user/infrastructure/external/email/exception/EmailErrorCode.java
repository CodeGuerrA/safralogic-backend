package com.safralogic.backend.modules.user.infrastructure.external.email.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Enum que centraliza os codigos de erro relacionados ao envio de email.
 *
 * <p>Cada constante mapeia para uma chave no {@code messages.properties},
 * usada pelo {@code I18nMessageResolver} para gerar mensagens amigaveis na resposta da API.</p>
 *
 * <p>Fluxo: Exception usa {@code getErrorCode()} → Handler monta resposta → I18n resolve mensagem.</p>
 *
 * @see EmailException
 * @see EmailSendException
 * @see EmailTemplateException
 */
@Getter
@RequiredArgsConstructor
public enum EmailErrorCode {

    EMAIL_SEND_FAILED("email.send.failed"),
    EMAIL_TEMPLATE_ERROR("email.template.error");

    private final String errorCode;
}
