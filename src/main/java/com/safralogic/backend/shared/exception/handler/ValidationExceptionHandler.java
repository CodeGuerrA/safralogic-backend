package com.safralogic.backend.shared.exception.handler;

import java.util.ArrayList;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.context.request.WebRequest;

import com.safralogic.backend.shared.exception.dto.AdvancedErrorResponse;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class ValidationExceptionHandler {

    private final I18nMessageResolver messageResolver;
    private final ExceptionResponseBuilder responseBuilder;

    public ResponseEntity<AdvancedErrorResponse> handle(MethodArgumentNotValidException ex, WebRequest request) {
        List<String> fieldErrors = extractFieldErrors(ex);
        List<String> messages = buildValidationMessages(fieldErrors);

        AdvancedErrorResponse response = responseBuilder.build(
                HttpStatus.BAD_REQUEST,
                messageResolver.resolve("error.validation"),
                messages,
                request);

        log.warn("Validation error at {}: fields={}", WebRequestUtils.extractPath(request), fieldErrors);
        return ResponseEntity.badRequest().body(response);
    }

    public ResponseEntity<AdvancedErrorResponse> handleIllegalArgument(IllegalArgumentException ex, WebRequest request) {
        AdvancedErrorResponse response = responseBuilder.build(
                HttpStatus.BAD_REQUEST,
                messageResolver.resolve("error.badrequest"),
                messageResolver.resolveWithDetail("error.badrequest"),
                request);

        log.warn("IllegalArgumentException at {}: {}", WebRequestUtils.extractPath(request), ex.getMessage(), ex);
        return ResponseEntity.badRequest().body(response);
    }

    private List<String> extractFieldErrors(MethodArgumentNotValidException ex) {
        return ex.getBindingResult()
                .getFieldErrors()
                .stream()
                .map(FieldError::getDefaultMessage)
                .toList();
    }

    private List<String> buildValidationMessages(List<String> fieldErrors) {
        List<String> messages = new ArrayList<>(fieldErrors.size() + 1);
        messages.add(messageResolver.resolveWithDetail("error.validation"));
        messages.addAll(fieldErrors);
        return messages;
    }
}
