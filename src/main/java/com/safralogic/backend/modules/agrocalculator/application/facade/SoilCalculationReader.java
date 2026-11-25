package com.safralogic.backend.modules.agrocalculator.application.facade;

import java.math.BigDecimal;

import com.safralogic.backend.modules.agrocalculator.domain.dto.FieldFertilization;
import com.safralogic.backend.modules.agrocalculator.domain.dto.FieldGypsum;
import com.safralogic.backend.modules.agrocalculator.domain.dto.FieldLiming;
import com.safralogic.backend.modules.agrocalculator.domain.dto.FieldSoilInterpretation;
import com.safralogic.backend.modules.agrocalculator.domain.dto.SoilSelection;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;

/**
 * Papel de quem só lê os cálculos do laudo de um talhão, sem gravar nada (hoje, o assistente). Cada leitura parte do
 * talhão e da escolha da pessoa ({@link SoilSelection}: o número ou o rótulo da lista, nunca um id de laudo ou de
 * camada), conferida entre os laudos do dono (talhão de outra conta responde como inexistente). As fases seguem a
 * calculadora da tela: faltando escolha, sai
 * {@link com.safralogic.backend.modules.agrocalculator.application.exception.SoilChoiceRequiredException} com as
 * opções; o que falta para calcular sai como
 * {@link com.safralogic.backend.modules.agrocalculator.application.exception.SoilCalculationUnavailableException}.
 */
public interface SoilCalculationReader {

    /** As classes de fertilidade da camada escolhida do laudo escolhido. */
    FieldSoilInterpretation interpret(Long fieldId, SoilSelection selection, String userId);

    /**
     * A adubação para a produtividade esperada em sacas de 60 kg por hectare. A conversão para t/ha, que o domínio
     * usa, é feita aqui (0,1 a 30 t/ha, como na API); fora da faixa, recusa dizendo o que corrigir.
     */
    FieldFertilization recommendFertilization(Long fieldId, BigDecimal expectedYieldBagsPerHectare,
            SoilSelection selection, String userId);

    /**
     * Como {@link #recommendFertilization}, para a produtividade em toneladas por hectare. A faixa (0,12 a 30 t/ha,
     * o mesmo que 2 a 500 sacas de 60 kg) é conferida no valor informado, antes de qualquer conta, e a conversão
     * para sacas é feita aqui, nunca pelo modelo.
     */
    FieldFertilization recommendFertilizationInTons(Long fieldId, BigDecimal expectedYieldTonsPerHectare,
            SoilSelection selection, String userId);

    /**
     * A calagem pelo método pedido. Sem método, vale o da região quando ela aceita um só; quando aceita mais de um
     * (MG), a pessoa escolhe, com o padrão da região marcado.
     */
    FieldLiming calculateLiming(Long fieldId, AgronomicMethod method, SoilSelection selection, String userId);

    /** A gessagem pelo método que a região da fazenda calibra. */
    FieldGypsum calculateGypsum(Long fieldId, SoilSelection selection, String userId);
}
