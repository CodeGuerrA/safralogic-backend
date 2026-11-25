package com.safralogic.backend.modules.ai.infrastructure.agent.support;

import java.util.Map;

import org.springframework.ai.chat.model.ToolContext;

public class ExtractUtils {

    private static final String REQUEST_ID = "requestId";
    private static final String USER_ID = "userId";
    private static final String CONVERSATION_ID = "conversationId";

    public static String extractRequestId(ToolContext toolContext) {
        if (toolContext == null) return null;
        Object id = toolContext.getContext().get(REQUEST_ID);
        return id instanceof String s ? s : null;
    }

    /**
     * O usuário dono dos dados da chamada (SEC-04). Vem do ToolContext, que o
     * worker monta com o sub do JWT — o modelo não vê nem altera. Nunca aceitar
     * userId como parâmetro de ferramenta: quem preenche parâmetro é o modelo, e
     * um pedido ("use o userId X") ou texto injetado trocaria o dono.
     */
    public static String requireUserId(ToolContext toolContext) {
        Object userId = toolContext == null ? null : toolContext.getContext().get(USER_ID);
        if (userId instanceof String s && !s.isBlank()) {
            return s;
        }
        throw new IllegalStateException("Chamada de ferramenta sem usuário no contexto do servidor.");
    }

    /**
     * O contexto que todo worker passa às ferramentas: a requisição, o dono dos dados e a conversa na memória (a
     * do usuário, que os especialistas de ferramentas dividem).
     */
    public static Map<String, Object> toolContext(String requestId, String userId) {
        return toolContext(requestId, userId, userId);
    }

    /** Como o outro, para o especialista que guarda as trocas numa conversa própria. */
    public static Map<String, Object> toolContext(String requestId, String userId, String conversationId) {
        if (userId == null || userId.isBlank()) {
            throw new IllegalArgumentException("Contexto de ferramenta exige o usuário autenticado.");
        }
        return Map.of(REQUEST_ID, requestId, USER_ID, userId, CONVERSATION_ID, conversationId);
    }

    /** A conversa onde o especialista guarda as trocas; sem ela no contexto, a do usuário. */
    public static String conversationId(ToolContext toolContext, String userId) {
        Object conversationId = toolContext == null ? null : toolContext.getContext().get(CONVERSATION_ID);
        return conversationId instanceof String s && !s.isBlank() ? s : userId;
    }
}
