package com.safralogic.backend.modules.agrocalculator.application.facade;

import java.math.BigDecimal;

import com.safralogic.backend.modules.agrocalculator.domain.dto.FieldFertilization;
import com.safralogic.backend.modules.agrocalculator.domain.dto.FieldGypsum;
import com.safralogic.backend.modules.agrocalculator.domain.dto.FieldLiming;
import com.safralogic.backend.modules.agrocalculator.domain.dto.FieldSoilInterpretation;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;

/**
 * Papel de quem só lê os cálculos do laudo de um talhão, sem gravar nada (hoje, o assistente). Cada leitura parte do
 * talhão, nunca de um id de laudo ou de camada: o laudo e a camada são escolhidos aqui, entre os do dono, e o dono
 * é conferido (talhão de outra conta responde como inexistente). O que falta para calcular sai como
 * {@link com.safralogic.backend.modules.agrocalculator.application.exception.SoilCalculationUnavailableException}, com a mensagem pronta.
 */
public interface SoilCalculationReader {

    /** As classes de fertilidade da camada do laudo mais recente do talhão. */
    FieldSoilInterpretation interpret(Long fieldId, String userId);

    /**
     * A adubação para a produtividade esperada em sacas de 60 kg por hectare. A conversão para t/ha, que o domínio
     * usa, é feita aqui (0,1 a 30 t/ha, como na API); fora da faixa, recusa dizendo o que corrigir.
     */
    FieldFertilization recommendFertilization(Long fieldId, BigDecimal expectedYieldBagsPerHectare, String userId);

    /** A calagem pelo método pedido; {@code null} usa o padrão da região da fazenda. */
    FieldLiming calculateLiming(Long fieldId, AgronomicMethod method, String userId);

    /** A gessagem pelo método que a região da fazenda calibra. */
    FieldGypsum calculateGypsum(Long fieldId, String userId);
}
