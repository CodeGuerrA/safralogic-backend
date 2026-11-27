package com.safralogic.backend.modules.visit.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.visit.domain.enums.VisitErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;

import lombok.Getter;

@Getter
public class VisitBusinessException extends BusinessException {

    private final VisitErrorCode visitErrorCode;

    private static HttpStatus resolveStatus(VisitErrorCode code) {
        return switch (code) {
            case VISIT_NO_ACTIVE_CYCLE, VISIT_DIAGNOSTIC_ITEM_UNRESOLVED, VISIT_DATE_OUTSIDE_CYCLE,
                 VISIT_PHOTO_LIMIT_REACHED ->
                HttpStatus.UNPROCESSABLE_ENTITY;
            case VISIT_ALREADY_FINALIZED, VISIT_CLIENT_REQUEST_ID_CONFLICT, VISIT_FINISH_CHANGED -> HttpStatus.CONFLICT;
            case VISIT_AGRILIBRARY_ITEM_NOT_FOUND, VISIT_PHOTO_NOT_FOUND -> HttpStatus.NOT_FOUND;
            case VISIT_PHOTO_TOO_LARGE -> HttpStatus.PAYLOAD_TOO_LARGE;
            case VISIT_CREATE_FAILED, VISIT_READ_FAILED,
                 VISIT_UPDATE_FAILED, VISIT_PHOTO_UPLOAD_FAILED -> HttpStatus.INTERNAL_SERVER_ERROR;
            default -> HttpStatus.BAD_REQUEST;
        };
    }

    public VisitBusinessException(VisitErrorCode code, String message) {
        super(code.getMessageKey(), message, resolveStatus(code));
        this.visitErrorCode = code;
    }

    public VisitBusinessException(VisitErrorCode code, String message, Throwable cause) {
        super(code.getMessageKey(), message, cause, resolveStatus(code));
        this.visitErrorCode = code;
    }
}
