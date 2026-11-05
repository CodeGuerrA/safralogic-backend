package com.safralogic.backend.shared.exception.handler;
import com.safralogic.backend.shared.exception.BusinessException;

import jakarta.persistence.EntityNotFoundException;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.data.mapping.PropertyReferenceException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

import com.safralogic.backend.shared.exception.dto.AdvancedErrorResponse;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Handler global de exceções para a API REST.
 * Orquestra a delegação para handlers especializados seguindo SRP.
 */
@Slf4j
@RestControllerAdvice
@RequiredArgsConstructor
public class AdvancedGlobalExceptionHandler {

    private final ValidationExceptionHandler validationHandler;
    private final BusinessExceptionHandler businessHandler;
    private final SecurityExceptionHandler securityHandler;
    private final PersistenceExceptionHandler persistenceHandler;
    private final GenericExceptionHandler genericHandler;

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<AdvancedErrorResponse> handleValidationException(
            MethodArgumentNotValidException ex, WebRequest request) {
        log.debug("Delegando para ValidationHandler: {}", ex.getClass().getSimpleName());
        return validationHandler.handle(ex, request);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<AdvancedErrorResponse> handleIllegalArgumentException(
            IllegalArgumentException ex, WebRequest request) {
        log.debug("Delegando para ValidationHandler (IllegalArgument): {}", ex.getMessage());
        return validationHandler.handleIllegalArgument(ex, request);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<AdvancedErrorResponse> handleHttpMessageNotReadable(
            HttpMessageNotReadableException ex, WebRequest request) {
        log.debug("Delegando para ValidationHandler (corpo ilegível): {}", ex.getMessage());
        return validationHandler.handleUnreadableBody(ex, request);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<AdvancedErrorResponse> handleMaxUploadSizeExceeded(
            MaxUploadSizeExceededException ex, WebRequest request) {
        log.debug("Delegando para ValidationHandler (upload grande demais)");
        return validationHandler.handleUploadTooLarge(ex, request);
    }

    @ExceptionHandler(MissingServletRequestPartException.class)
    public ResponseEntity<AdvancedErrorResponse> handleMissingRequestPart(
            MissingServletRequestPartException ex, WebRequest request) {
        log.debug("Delegando para ValidationHandler (parte multipart ausente)");
        return validationHandler.handleMissingPart(ex, request);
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
}
