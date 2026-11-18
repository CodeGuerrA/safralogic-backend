package com.safralogic.backend.modules.ai.application.event;

/**
 * Como o chat distingue um evento (cartão de Confirmar, botões, "pensando", "pronto") de texto do modelo: o evento
 * chega como JSON que começa com {@code {"event":}. A regra mora aqui, num lugar só: quem entrega o evento (o
 * controller), quem tira os eventos do texto (o especialista) e quem impede o modelo de imitá-lo ({@code ModelText})
 * precisam concordar, ou um evento falso passaria.
 */
public final class ChatEvents {

    public static final String PREFIX = "{\"event\":";

    /** O caractere invisível que {@code ModelText} põe na frente do texto do modelo que imita um evento. */
    public static final String ZERO_WIDTH_SPACE = "\u200B";

    /** A quebra de parágrafo que separa dois trechos de texto que o modelo disse em momentos diferentes. */
    public static final String PARAGRAPH_BREAK = "\n\n";

    private ChatEvents() {
    }

    public static boolean isEvent(String chunk) {
        return chunk != null && chunk.startsWith(PREFIX);
    }
}
