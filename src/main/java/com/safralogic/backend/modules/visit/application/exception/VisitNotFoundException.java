package com.safralogic.backend.modules.visit.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.visit.domain.enums.VisitErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;

import lombok.Getter;

@Getter
public class VisitNotFoundException extends BusinessException {

    private final Long visitId;

    public VisitNotFoundException(Long visitId) {
        super(VisitErrorCode.VISIT_NOT_FOUND.getMessageKey(),
                "Visita não encontrada: id=" + visitId,
                HttpStatus.NOT_FOUND);
        this.visitId = visitId;
        if (visitId != null) {
            addMetadata("visitId", visitId);
        }
    }
}
