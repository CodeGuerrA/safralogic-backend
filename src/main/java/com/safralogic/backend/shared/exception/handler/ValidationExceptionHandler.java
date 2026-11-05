package com.safralogic.backend.shared.exception.handler;

import java.util.ArrayList;
import java.util.List;

import org.springframework.data.mapping.PropertyReferenceException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.stereotype.Component;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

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

    /**
     * Corpo que o Jackson não consegue ler (JSON quebrado, campo de enum que não
     * existe, número em texto): é erro de quem chamou, 400 — não falha do servidor.
     */
    public ResponseEntity<AdvancedErrorResponse> handleUnreadableBody(HttpMessageNotReadableException ex,
            WebRequest request) {
        AdvancedErrorResponse response = responseBuilder.build(
                HttpStatus.BAD_REQUEST,
                messageResolver.resolve("error.unreadable-body"),
                messageResolver.resolveWithDetail("error.unreadable-body"),
                request);

        log.warn("Corpo ilegível em {}: {}", WebRequestUtils.extractPath(request), ex.getMostSpecificCause().getMessage());
        return ResponseEntity.badRequest().body(response);
    }

    /**
     * Upload acima do limite do servlet (spring.servlet.multipart.*): é erro de quem enviou, 413
     * com mensagem em português. O teto de cada tipo de arquivo fica abaixo e vem da regra de negócio.
     */
    public ResponseEntity<AdvancedErrorResponse> handleUploadTooLarge(MaxUploadSizeExceededException ex,
            WebRequest request) {
        AdvancedErrorResponse response = responseBuilder.build(
                HttpStatus.PAYLOAD_TOO_LARGE,
                messageResolver.resolve("error.upload-too-large"),
                messageResolver.resolveWithDetail("error.upload-too-large"),
                request);

        // Sem o tamanho na mensagem: pelo Tomcat, ex.getMaxUploadSize() chega como -1.
        log.warn("Upload acima do limite em {}", WebRequestUtils.extractPath(request));
        return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE).body(response);
    }

    /**
     * Envio multipart sem a parte esperada (ex.: "foto" no lugar de "file"): erro de quem chamou, 400.
     * Sem o nome da parte na resposta, para não devolver ao cliente o que ele mesmo mandou.
     */
    public ResponseEntity<AdvancedErrorResponse> handleMissingPart(MissingServletRequestPartException ex,
            WebRequest request) {
        AdvancedErrorResponse response = responseBuilder.build(
                HttpStatus.BAD_REQUEST,
                messageResolver.resolve("error.missing-request-part"),
                messageResolver.resolveWithDetail("error.missing-request-part"),
                request);

        log.warn("Parte multipart ausente em {}: {}", WebRequestUtils.extractPath(request), ex.getRequestPartName());
        return ResponseEntity.badRequest().body(response);
    }

    /**
     * Ordenação por campo inexistente: erro de quem chamou, 400. O valor vem do cliente,
     * então não vai nem para a resposta nem para o log.
     */
    public ResponseEntity<AdvancedErrorResponse> handleInvalidSort(PropertyReferenceException ex,
            WebRequest request) {
        AdvancedErrorResponse response = responseBuilder.build(
                HttpStatus.BAD_REQUEST,
                messageResolver.resolve("error.invalid-sort"),
                messageResolver.resolveWithDetail("error.invalid-sort"),
                request);

        log.warn("Ordenação inválida em {}", WebRequestUtils.extractPath(request));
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
