package com.safralogic.backend.modules.sync.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.sync.domain.enums.SyncErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;

import lombok.Getter;

@Getter
public class SyncBusinessException extends BusinessException {

    private final SyncErrorCode syncErrorCode;

    private static HttpStatus resolveStatus(SyncErrorCode code) {
        return switch (code) {
            case SYNC_ENTITY_UNKNOWN -> HttpStatus.NOT_FOUND;
            case SYNC_CURSOR_EXPIRED -> HttpStatus.GONE;
            case SYNC_CURSOR_INVALID, SYNC_LIMIT_INVALID -> HttpStatus.BAD_REQUEST;
        };
    }

    /** A mensagem vai só para o log; a resposta usa o texto traduzido da chave, sem detalhe do motivo. */
    public SyncBusinessException(SyncErrorCode code, String message) {
        super(code.getMessageKey(), message, resolveStatus(code));
        this.syncErrorCode = code;
    }
}
