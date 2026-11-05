package com.safralogic.backend.shared.sync;

/**
 * A constraint única (dono, clientRequestId) barrou a gravação: já existe registro com esse
 * identificador de envio. Fica dentro do módulo; quem cria decide a resposta (reler e devolver).
 */
public class DuplicateClientRequestException extends RuntimeException {

    public DuplicateClientRequestException(Throwable cause) {
        super("Identificador de envio já usado por este usuário", cause);
    }
}
