package com.safralogic.backend.shared.exception.handler;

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
public class GenericExceptionHandler {

    private final I18nMessageResolver messageResolver;
    private final ExceptionResponseBuilder responseBuilder;

    public ResponseEntity<AdvancedErrorResponse> handle(Exception ex, WebRequest request) {
        AdvancedErrorResponse response = responseBuilder.build(
                HttpStatus.INTERNAL_SERVER_ERROR,
                messageResolver.resolve("error.internal"),
                messageResolver.resolveWithDetail("error.internal"),
                request);

        log.error("Unexpected error at {}", WebRequestUtils.extractPath(request), ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
    }
}
