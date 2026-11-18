package com.safralogic.backend.modules.ai.application.port;

/** Encerra o fluxo da conversa quando a ferramenta conclui o passo que o mantinha aberto. */
public interface FlowCloser {

    void clearFlow(String userId);
}
