package com.safralogic.backend.shared.sync;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.shared.exception.BusinessException;

/** 422: a data de campo enviada está mais de 24 h à frente do relógio do servidor (relógio do aparelho errado). */
public class ClientDateInFutureException extends BusinessException {

    public static final String MESSAGE_KEY = "sync.client-date-in-future";

    public ClientDateInFutureException(String field) {
        super(MESSAGE_KEY, "Data de campo no futuro: " + field, HttpStatus.UNPROCESSABLE_ENTITY);
    }
}
