package com.safralogic.backend.modules.agrocalculator.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.shared.exception.BusinessException;

/**
 * O cálculo a partir do laudo do talhão não pode ser feito agora (sem laudo lido, camada não ligada, teor faltando,
 * talhão sem cultura): a mensagem diz o que falta e onde resolver na tela, sem identificador técnico.
 */
public class SoilCalculationUnavailableException extends BusinessException {

    public SoilCalculationUnavailableException(String message) {
        super("soil-calculation.unavailable", message, HttpStatus.UNPROCESSABLE_ENTITY);
    }
}
