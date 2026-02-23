package com.safralogic.backend.shared.exception.handler;

import org.springframework.web.context.request.WebRequest;

public final class WebRequestUtils {

    private WebRequestUtils() {
    }

    public static String extractPath(WebRequest request) {
        return request.getDescription(false).replace("uri=", "");
    }
}
