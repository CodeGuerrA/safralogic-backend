package com.safralogic.backend.modules.ai.application.event;

/**
 * Como o chat distingue um evento (cartão de Confirmar, botões, "pensando", "pronto") de texto do modelo: o evento
 * chega como JSON que começa com {@code {"event":}. A regra mora aqui, num lugar só: quem entrega o evento (o
 * controller), quem tira os eventos do texto (o especialista) e quem impede o modelo de imitá-lo ({@code ModelText})
 * precisam concordar, ou um evento falso passaria.
 */
public final class ChatEvents {

    public static final String PREFIX = "{\"event\":";

    private ChatEvents() {
    }

    public static boolean isEvent(String chunk) {
        return chunk != null && chunk.startsWith(PREFIX);
    }
}
