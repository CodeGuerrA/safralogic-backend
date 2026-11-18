package com.safralogic.backend.modules.ai.infrastructure.agent.event;

import com.safralogic.backend.modules.ai.application.event.ChatEvents;

import reactor.core.publisher.Flux;

/**
 * Texto que vem do modelo nunca pode se passar por evento do chat. O controller entrega como evento todo trecho
 * que começa com {@code {"event":}; um modelo induzido (prompt injection) poderia escrever um
 * {@code pending_action} falso ou um botão de escolha. Por isso o texto do modelo passa por aqui na entrada do
 * fluxo: se começa como evento, ganha um caractere invisível na frente e chega ao chat como texto.
 *
 * <p>
 * O formato dos eventos no fio não muda; só o texto do modelo deixa de poder imitá-los.
 */
public final class ModelText {

    private static final String ZERO_WIDTH_SPACE = "\u200B";

    private ModelText() {
    }

    public static String safe(String chunk) {
        return ChatEvents.isEvent(chunk) ? ZERO_WIDTH_SPACE + chunk : chunk;
    }

    public static Flux<String> safe(Flux<String> modelText) {
        return modelText.map(ModelText::safe);
    }
}
