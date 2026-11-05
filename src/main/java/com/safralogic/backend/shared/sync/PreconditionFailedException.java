package com.safralogic.backend.shared.sync;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.shared.exception.BusinessException;

/** 412: o If-Match enviado não confere com a versão atual do registro (alguém alterou antes). */
public class PreconditionFailedException extends BusinessException {

    public static final String MESSAGE_KEY = "sync.precondition-failed";

    public PreconditionFailedException(String detail) {
        super(MESSAGE_KEY, detail, HttpStatus.PRECONDITION_FAILED);
    }
}
