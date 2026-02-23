package com.safralogic.backend.shared.exception.handler;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.WebRequest;

import com.safralogic.backend.shared.exception.dto.AdvancedErrorResponse;

@Component
public class ExceptionResponseBuilder {

    public AdvancedErrorResponse build(HttpStatus status, String error, List<String> messages, WebRequest request) {
        return AdvancedErrorResponse.builder()
                .timestamp(LocalDateTime.now())
                .status(status.value())
                .error(error)
                .messages(messages)
                .path(extractPath(request))
                .build();
    }

    public AdvancedErrorResponse build(HttpStatus status, String error, String message, WebRequest request) {
        return build(status, error, List.of(message), request);
    }

    private String extractPath(WebRequest request) {
        return request.getDescription(false).replace("uri=", "");
    }
}
