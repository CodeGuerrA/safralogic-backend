package com.safralogic.backend.shared.exception.handler;
import com.safralogic.backend.shared.exception.BusinessException;

import java.util.List;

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
        HttpStatus status = ex.getHttpStatus();
        String i18nMessage = messageResolver.resolve(ex.getErrorCode());
        String i18nDetail = messageResolver.resolveWithDetail(ex.getErrorCode());

        AdvancedErrorResponse response = responseBuilder.build(
                status,
                i18nMessage,
                List.of(i18nDetail),
                request,
                ex.getPublicCode());

        log.warn("{} [{}] at {}", ex.getClass().getSimpleName(), ex.getErrorCode(),
                WebRequestUtils.extractPath(request), ex);
        return ResponseEntity.status(status).body(response);
    }
}
