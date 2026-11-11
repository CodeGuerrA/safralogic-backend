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

    /**
     * Exceção do próprio Spring MVC (id fora do formato, parâmetro faltando, rota inexistente, método errado):
     * mantém o status que o Spring escolheu, no corpo de erro da API. Erro de quem chamou é aviso no log; só
     * 5xx leva a pilha, e a resposta nunca carrega a causa.
     */
    public ResponseEntity<AdvancedErrorResponse> handleFrameworkError(Exception ex, HttpStatus status,
            WebRequest request) {
        String baseKey = switch (status) {
            case NOT_FOUND -> "error.notfound";
            case METHOD_NOT_ALLOWED -> "error.method-not-allowed";
            case UNSUPPORTED_MEDIA_TYPE -> "error.unsupported-media-type";
            default -> status.is5xxServerError() ? "error.internal" : "error.badrequest";
        };
        AdvancedErrorResponse response = responseBuilder.build(status, messageResolver.resolve(baseKey),
                messageResolver.resolveWithDetail(baseKey), request);

        if (status.is5xxServerError()) {
            log.error("Erro do Spring MVC em {}", WebRequestUtils.extractPath(request), ex);
        } else {
            log.warn("Requisição recusada em {}: {} ({})", WebRequestUtils.extractPath(request),
                    ex.getClass().getSimpleName(), status.value());
        }
        return ResponseEntity.status(status).body(response);
    }
}
