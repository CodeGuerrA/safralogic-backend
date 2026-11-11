package com.safralogic.backend.shared.exception.handler;
import com.safralogic.backend.shared.exception.BusinessException;
import com.safralogic.backend.shared.exception.DomainRuleException;

import jakarta.persistence.EntityNotFoundException;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.data.mapping.PropertyReferenceException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

import com.safralogic.backend.shared.exception.dto.AdvancedErrorResponse;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Handler global de exceções para a API REST.
 * Orquestra a delegação para handlers especializados seguindo SRP.
 *
 * <p>Estende {@link ResponseEntityExceptionHandler}, que trata as exceções embutidas do Spring MVC (id fora do
 * formato, parâmetro faltando, rota inexistente, método errado, mídia não suportada) com o status próprio de
 * cada uma. O corpo sai no formato {@link AdvancedErrorResponse} pelo ponto único
 * {@link #handleExceptionInternal}; o catch-all de {@link Exception} fica só para o que ninguém previu (500).
 * Referência: Spring Framework, "Error Responses" (web/webmvc/mvc-ann-rest-exceptions).
 */
@Slf4j
@RestControllerAdvice
@RequiredArgsConstructor
public class AdvancedGlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private final ValidationExceptionHandler validationHandler;
    private final BusinessExceptionHandler businessHandler;
    private final SecurityExceptionHandler securityHandler;
    private final PersistenceExceptionHandler persistenceHandler;
    private final GenericExceptionHandler genericHandler;

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<AdvancedErrorResponse> handleIllegalArgumentException(
            IllegalArgumentException ex, WebRequest request) {
        log.debug("Delegando para ValidationHandler (IllegalArgument): {}", ex.getMessage());
        return validationHandler.handleIllegalArgument(ex, request);
    }

    @ExceptionHandler(PropertyReferenceException.class)
    public ResponseEntity<AdvancedErrorResponse> handleInvalidSort(
            PropertyReferenceException ex, WebRequest request) {
        log.debug("Delegando para ValidationHandler (ordenação inválida)");
        return validationHandler.handleInvalidSort(ex, request);
    }

    /** O repositório do Spring Data pode embrulhar a ordenação inválida nesta exceção. */
    @ExceptionHandler(InvalidDataAccessApiUsageException.class)
    public ResponseEntity<AdvancedErrorResponse> handleDataAccessUsage(
            InvalidDataAccessApiUsageException ex, WebRequest request) {
        if (ex.getCause() instanceof PropertyReferenceException invalidSort) {
            return handleInvalidSort(invalidSort, request);
        }
        return genericHandler.handle(ex, request);
    }

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<AdvancedErrorResponse> handleBusinessException(
            BusinessException ex, WebRequest request) {
        log.debug("Delegando para BusinessHandler: {} [{}]", ex.getClass().getSimpleName(), ex.getErrorCode());
        return businessHandler.handle(ex, request);
    }

    @ExceptionHandler(DomainRuleException.class)
    public ResponseEntity<AdvancedErrorResponse> handleDomainRuleException(
            DomainRuleException ex, WebRequest request) {
        log.debug("Delegando para BusinessHandler: {} [{}]", ex.getClass().getSimpleName(), ex.getMessageKey());
        return businessHandler.handle(ex, request);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<AdvancedErrorResponse> handleAccessDeniedException(
            AccessDeniedException ex, WebRequest request) {
        log.debug("Delegando para SecurityHandler (AccessDenied)");
        return securityHandler.handleAccessDenied(ex, request);
    }

    @ExceptionHandler(EntityNotFoundException.class)
    public ResponseEntity<AdvancedErrorResponse> handleEntityNotFoundException(
            EntityNotFoundException ex, WebRequest request) {
        log.debug("Delegando para PersistenceHandler (EntityNotFound)");
        return persistenceHandler.handleEntityNotFound(ex, request);
    }

    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    public ResponseEntity<AdvancedErrorResponse> handleRecordGone(
            ObjectOptimisticLockingFailureException ex, WebRequest request) {
        log.debug("Delegando para PersistenceHandler (registro excluído durante a gravação)");
        return persistenceHandler.handleRecordGone(ex, request);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<AdvancedErrorResponse> handleDataIntegrityViolationException(
            DataIntegrityViolationException ex, WebRequest request) {
        log.debug("Delegando para PersistenceHandler (DataIntegrityViolation)");
        return persistenceHandler.handleDataIntegrityViolation(ex, request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<AdvancedErrorResponse> handleAllExceptions(
            Exception ex, WebRequest request) {
        log.debug("Delegando para GenericHandler: {}", ex.getClass().getSimpleName());
        return genericHandler.handle(ex, request);
    }

    // Exceções do Spring MVC que já tinham mensagem própria: delegam aos handlers de sempre.

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        log.debug("Delegando para ValidationHandler: {}", ex.getClass().getSimpleName());
        return widen(validationHandler.handle(ex, request));
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        log.debug("Delegando para ValidationHandler (corpo ilegível): {}", ex.getMessage());
        return widen(validationHandler.handleUnreadableBody(ex, request));
    }

    @Override
    protected ResponseEntity<Object> handleMaxUploadSizeExceededException(MaxUploadSizeExceededException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        log.debug("Delegando para ValidationHandler (upload grande demais)");
        return widen(validationHandler.handleUploadTooLarge(ex, request));
    }

    @Override
    protected ResponseEntity<Object> handleMissingServletRequestPart(MissingServletRequestPartException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        log.debug("Delegando para ValidationHandler (parte multipart ausente)");
        return widen(validationHandler.handleMissingPart(ex, request));
    }

    /**
     * Ponto único das demais exceções do Spring MVC: mantém o status e os cabeçalhos da exceção (como o
     * Allow do 405) e troca o ProblemDetail do Spring pelo corpo de erro da API.
     */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body, HttpHeaders headers,
            HttpStatusCode statusCode, WebRequest request) {
        if (statusCode.isSameCodeAs(HttpStatus.NOT_ACCEPTABLE)) {
            // O cliente não aceita JSON: um corpo JSON falharia de novo. Fica o comportamento do Spring.
            return super.handleExceptionInternal(ex, body, headers, statusCode, request);
        }
        HttpStatus status = HttpStatus.valueOf(statusCode.value());
        ResponseEntity<AdvancedErrorResponse> response = genericHandler.handleFrameworkError(ex, status, request);
        return ResponseEntity.status(status).headers(headers).body(response.getBody());
    }

    private static ResponseEntity<Object> widen(ResponseEntity<AdvancedErrorResponse> response) {
        return ResponseEntity.status(response.getStatusCode()).headers(response.getHeaders())
                .body(response.getBody());
    }
}
