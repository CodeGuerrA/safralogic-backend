package com.safralogic.backend.modules.zarc.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.zarc.domain.enums.ZarcErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;

/**
 * Erro de regra do ZARC: parâmetro inválido é 400; pedido bem formado que a regra recusa é 422. O {@code publicCode}
 * opcional leva o motivo estável (o PlantingWindowStatus da janela indisponível) para a tela decidir sem ler texto.
 */
public class ZarcBusinessException extends BusinessException {

    private final String publicCode;

    public ZarcBusinessException(ZarcErrorCode errorCode, String message) {
        this(errorCode, message, null);
    }

    public ZarcBusinessException(ZarcErrorCode errorCode, String message, String publicCode) {
        super(errorCode.getMessageKey(), message, statusOf(errorCode));
        this.publicCode = publicCode;
    }

    @Override
    public String getPublicCode() {
        return publicCode;
    }

    private static HttpStatus statusOf(ZarcErrorCode errorCode) {
        return switch (errorCode) {
            case CULTIVAR_CYCLE_NOT_IN_WINDOW, WINDOW_UNAVAILABLE -> HttpStatus.UNPROCESSABLE_ENTITY;
            case INVALID_SOIL_CODE, INVALID_MANAGEMENT, INVALID_MANAGEMENT_LEVEL -> HttpStatus.BAD_REQUEST;
        };
    }
}
