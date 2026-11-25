package com.safralogic.backend.modules.ai.application.port;

/** Uma fala da conversa, como a aplicação a lê da memória: quem falou e o texto. Chamadas de ferramenta não entram. */
public record ConversationLine(Speaker speaker, String text) {

    /** Quem falou: a pessoa ou o assistente. */
    public enum Speaker {
        PERSON, ASSISTANT
    }
}
