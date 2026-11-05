package com.safralogic.backend.shared.exception.handler;

import static com.safralogic.backend.shared.util.BrazilDateTime.nowDateTime;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.WebRequest;

import com.safralogic.backend.shared.exception.dto.AdvancedErrorResponse;

@Component
public class ExceptionResponseBuilder {

    public AdvancedErrorResponse build(HttpStatus status, String error, List<String> messages, WebRequest request) {
        return AdvancedErrorResponse.builder()
                .timestamp(nowDateTime())
                .status(status.value())
                .error(error)
                .messages(messages)
                .path(extractPath(request))
                .build();
    }

    public AdvancedErrorResponse build(HttpStatus status, String error, String message, WebRequest request) {
        return build(status, error, List.of(message), request);
    }

    public AdvancedErrorResponse build(HttpStatus status, String error, List<String> messages, WebRequest request,
            String code) {
        return AdvancedErrorResponse.builder()
                .timestamp(nowDateTime())
                .status(status.value())
                .error(error)
                .messages(messages)
                .path(extractPath(request))
                .code(code)
                .build();
    }

    private String extractPath(WebRequest request) {
        return request.getDescription(false).replace("uri=", "");
    }
}
