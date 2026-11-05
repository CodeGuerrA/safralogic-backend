package com.safralogic.backend.modules.visit.application.exception;

/**
 * A constraint única (usuário, clientRequestId) barrou a gravação: já existe visita com esse
 * identificador de envio, ativa ou desativada. Fica dentro do módulo; quem cria decide a resposta.
 */
public class DuplicateClientRequestException extends RuntimeException {

    public DuplicateClientRequestException() {
        super("Identificador de envio já usado por este usuário");
    }

    public DuplicateClientRequestException(Throwable cause) {
        super("Identificador de envio já usado por este usuário", cause);
    }
}
