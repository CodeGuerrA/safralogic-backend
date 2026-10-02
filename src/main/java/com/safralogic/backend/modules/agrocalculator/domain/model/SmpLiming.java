package com.safralogic.backend.modules.agrocalculator.domain.model;

import java.math.BigDecimal;
import java.util.List;

import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;
import com.safralogic.backend.modules.agrocalculator.domain.enums.TargetPh;

public record SmpLiming(
        BigDecimal smpIndex,
        TargetPh targetPh,
        /** Dose tabelada, antes da correção pelo PRNT (base PRNT 100%). */
        BigDecimal tabulatedDoseTons,
        BigDecimal limestonePrnt,
        BigDecimal correctionFactor,
        /** Dose tabelada corrigida pelo PRNT: 0-20 cm, área total. */
        BigDecimal referenceDosePerHectareTons,
        LimeApplication application,
        /** Quantidade a aplicar, depois do ajuste de profundidade e superfície. */
        BigDecimal dosePerHectareTons,
        BigDecimal totalTons,
        /** Aviso de solo pouco tamponado (SMP acima de 6,3); nulo quando não se aplica. */
        String lowBufferWarning,
        /** Lembra a regra do plantio direto (Tabela 5.3) quando a profundidade é menor que 20 cm. */
        String noTillWarning,
        /**
         * Dose pelas equações de MO e Al do manual (solo pouco tamponado), ao lado da
         * tabela para o agrônomo decidir; nula sem SMP acima de 6,3 ou sem MO e Al.
         */
        LowBufferLiming lowBuffer,
        /** Custo da dose da tabela pelo preço informado; nulo sem preço. */
        CorrectionCost cost,
        /** Fita de cálculo: linha da tabela, fator do PRNT, dose, ajuste e total. */
        List<CalculationStep> steps,
        AgronomicMethod method) {
}
