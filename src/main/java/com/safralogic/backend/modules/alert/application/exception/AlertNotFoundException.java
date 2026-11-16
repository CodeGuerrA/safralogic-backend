package com.safralogic.backend.modules.alert.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.alert.domain.enums.AlertErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;

import lombok.Getter;

/** Alerta que não existe ou é de outro usuário: as duas situações respondem igual (404). */
@Getter
public class AlertNotFoundException extends BusinessException {

    private final Long alertId;

    public AlertNotFoundException(Long alertId) {
        super(AlertErrorCode.ALERT_NOT_FOUND.getMessageKey(), "Alerta não encontrado: id=" + alertId,
                HttpStatus.NOT_FOUND);
        this.alertId = alertId;
    }
}
