package com.safralogic.backend.shared.sync;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.shared.exception.BusinessException;

/** 409: clientRequestId já gasto por registro de outro alvo ou já excluído (a constraint o mantém preso). */
public class ClientRequestConflictException extends BusinessException {

    public static final String MESSAGE_KEY = "sync.client-request-id-conflict";

    public ClientRequestConflictException(Object clientRequestId) {
        super(MESSAGE_KEY, "clientRequestId já usado por outro registro: " + clientRequestId, HttpStatus.CONFLICT);
    }
}
