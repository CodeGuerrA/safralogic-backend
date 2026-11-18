package com.safralogic.backend.modules.ai.application.port;

import reactor.core.publisher.Flux;

/** Lê o anexo enviado no chat (laudo em PDF ou foto) e devolve o texto em pedaços, já seguro para o chat. */
public interface AttachmentReader {

    Flux<String> read(String fileBase64, String mimeType);
}
