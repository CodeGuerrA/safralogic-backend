package com.safralogic.backend.shared.exception.handler;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.WebRequest;

import com.safralogic.backend.shared.exception.dto.AdvancedErrorResponse;

import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class PersistenceExceptionHandler {

    private final I18nMessageResolver messageResolver;
    private final ExceptionResponseBuilder responseBuilder;

    public ResponseEntity<AdvancedErrorResponse> handleEntityNotFound(EntityNotFoundException ex, WebRequest request) {
        AdvancedErrorResponse response = responseBuilder.build(
                HttpStatus.NOT_FOUND,
                messageResolver.resolve("error.notfound"),
                messageResolver.resolveWithDetail("error.notfound"),
                request);

        log.warn("EntityNotFoundException at {}", WebRequestUtils.extractPath(request), ex);
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(response);
    }

    /**
     * Gravação de um registro que outra requisição excluiu no meio (leitura antiga, exclusão, gravação do objeto
     * inteiro). A maioria das entidades não tem @Version (ver ETags): esta falha só acontece quando a linha deixou de existir,
     * então a resposta é a de "não encontrado". A exceção é a safra (CycleJpaEntity tem @Version): o adaptador dela
     * converte o conflito de versão em 409 antes de chegar aqui. Conflito de versão de verdade é o If-Match, que responde 412.
     */
    public ResponseEntity<AdvancedErrorResponse> handleRecordGone(
            ObjectOptimisticLockingFailureException ex, WebRequest request) {

        AdvancedErrorResponse response = responseBuilder.build(
                HttpStatus.NOT_FOUND,
                messageResolver.resolve("error.notfound"),
                messageResolver.resolveWithDetail("error.notfound"),
                request);

        log.warn("Registro excluído durante a gravação at {}", WebRequestUtils.extractPath(request), ex);
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(response);
    }

    public ResponseEntity<AdvancedErrorResponse> handleDataIntegrityViolation(
            DataIntegrityViolationException ex, WebRequest request) {

        AdvancedErrorResponse response = responseBuilder.build(
                HttpStatus.CONFLICT,
                messageResolver.resolve("error.conflict"),
                messageResolver.resolveWithDetail("error.conflict"),
                request);

        log.error("DataIntegrityViolationException at {}", WebRequestUtils.extractPath(request), ex);
        return ResponseEntity.status(HttpStatus.CONFLICT).body(response);
    }
}
