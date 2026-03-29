package com.safralogic.backend.modules.ai.infrastructure.utils;

import org.springframework.ai.chat.model.ToolContext;

public class ExtractUtils {

    public static String extractRequestId(ToolContext toolContext) {
        if (toolContext == null) return null;
        Object id = toolContext.getContext().get("requestId");
        return id instanceof String s ? s : null;
    }
}
