package com.safralogic.backend.shared.exception.handler;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.WebRequest;

import com.safralogic.backend.modules.user.application.exception.AuthenticationException;
import com.safralogic.backend.shared.exception.dto.AdvancedErrorResponse;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class SecurityExceptionHandler {

    private final I18nMessageResolver messageResolver;
    private final ExceptionResponseBuilder responseBuilder;

    public ResponseEntity<AdvancedErrorResponse> handleAccessDenied(AccessDeniedException ex, WebRequest request) {
        AdvancedErrorResponse response = responseBuilder.build(
                HttpStatus.FORBIDDEN,
                messageResolver.resolve("error.forbidden"),
                messageResolver.resolveWithDetail("error.forbidden"),
                request);

        log.warn("AccessDeniedException at {}", WebRequestUtils.extractPath(request), ex);
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(response);
    }

    public ResponseEntity<AdvancedErrorResponse> handleAuthenticationException(AuthenticationException ex,
            WebRequest request) {
        AdvancedErrorResponse response = responseBuilder.build(
                HttpStatus.UNAUTHORIZED,
                "Falha na Autenticação",
                ex.getMessage(),
                request);

        log.info("AuthenticationException at {}: {}", WebRequestUtils.extractPath(request), ex.getMessage());
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(response);
    }
}
