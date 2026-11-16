package com.safralogic.backend.shared.exception.handler;
import com.safralogic.backend.shared.exception.BusinessException;
import com.safralogic.backend.shared.exception.DomainRuleException;

import java.util.List;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.WebRequest;

import com.safralogic.backend.shared.exception.dto.AdvancedErrorResponse;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class BusinessExceptionHandler {

    private final I18nMessageResolver messageResolver;
    private final ExceptionResponseBuilder responseBuilder;

    public ResponseEntity<AdvancedErrorResponse> handle(BusinessException ex, WebRequest request) {
        ResponseEntity<AdvancedErrorResponse> response = respond(ex.getHttpStatus(), ex.getErrorCode(), ex.getPublicCode(), ex,
                request);
        if (ex.getRetryAfterSeconds() == null) {
            return response;
        }
        return ResponseEntity.status(response.getStatusCode())
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(ex.getRetryAfterSeconds()))
                .body(response.getBody());
    }

    /** O domínio recusa sem escolher status: regra recusada é erro de quem pediu, 400. */
    public ResponseEntity<AdvancedErrorResponse> handle(DomainRuleException ex, WebRequest request) {
        return respond(HttpStatus.BAD_REQUEST, ex.getMessageKey(), null, ex, request);
    }

    private ResponseEntity<AdvancedErrorResponse> respond(HttpStatus status, String messageKey, String publicCode,
            RuntimeException ex, WebRequest request) {
        String i18nMessage = messageResolver.resolve(messageKey);
        String i18nDetail = messageResolver.resolveWithDetail(messageKey);

        AdvancedErrorResponse response = responseBuilder.build(
                status,
                i18nMessage,
                List.of(i18nDetail),
                request,
                publicCode);

        log.warn("{} [{}] at {}", ex.getClass().getSimpleName(), messageKey,
                WebRequestUtils.extractPath(request), ex);
        return ResponseEntity.status(status).body(response);
    }
}
