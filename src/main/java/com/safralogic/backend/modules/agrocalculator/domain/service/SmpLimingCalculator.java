package com.safralogic.backend.modules.agrocalculator.domain.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.Map;

import com.safralogic.backend.modules.agrocalculator.application.exception.AgroCalculationBusinessException;
import com.safralogic.backend.modules.agrocalculator.domain.dto.SmpLimingDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgroCalculationErrorCode;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;
import com.safralogic.backend.modules.agrocalculator.domain.enums.TargetPh;
import com.safralogic.backend.modules.agrocalculator.domain.model.SmpLiming;

/**
 * Necessidade de calcário pelo índice SMP — método oficial do RS e de SC.
 *
 * A dose não é fórmula: é tabelada. Os valores abaixo são a Tabela 6.2 do
 * Manual de Adubação e de Calagem para os Estados do RS e de SC (Comissão de
 * Química e Fertilidade do Solo — SBCS/NRS), transcrita na íntegra. Cada linha
 * traz a dose para pH em água 5,5, 6,0 e 6,5, sempre com PRNT 100%.
 */
public class SmpLimingCalculator {

    /** Tabela 6.2 do manual: índice SMP -> dose (t/ha, PRNT 100%) para pH 5,5 / 6,0 / 6,5. */
    private static final Map<String, BigDecimal[]> TABELA_6_2 = criarTabela();

    private static final BigDecimal SMP_MINIMO = new BigDecimal("4.4");
    private static final BigDecimal SMP_MAXIMO = new BigDecimal("6.9");
    private static final BigDecimal CEM = new BigDecimal("100");
    private static final int ESCALA = 2;
    private static final RoundingMode MODO = RoundingMode.HALF_EVEN;

    public SmpLiming calculate(SmpLimingDomainRequest request) {
        BigDecimal smp = request.smpIndex();
        TargetPh alvo = request.targetPh();
        BigDecimal prnt = request.limestonePrnt();

        if (smp == null || alvo == null) {
            throw new AgroCalculationBusinessException(
                    AgroCalculationErrorCode.AGRO_CALCULATION_MISSING_VALUE,
                    "Índice SMP e pH desejado são obrigatórios");
        }
        if (prnt == null || prnt.signum() <= 0) {
            throw new AgroCalculationBusinessException(
                    AgroCalculationErrorCode.AGRO_CALCULATION_OUT_OF_RANGE,
                    "O PRNT do calcário deve ser maior que zero");
        }

        BigDecimal doseTabelada = doseTabelada(smp, alvo);
        BigDecimal fator = CEM.divide(prnt, 4, MODO);
        BigDecimal dose = doseTabelada.multiply(fator).setScale(ESCALA, MODO);

        BigDecimal total = request.areaHectares() == null ? null
                : dose.multiply(request.areaHectares()).setScale(ESCALA, MODO);

        return new SmpLiming(smp, alvo, doseTabelada, prnt, fator.setScale(ESCALA, MODO),
                dose, total, AgronomicMethod.LIMING_SMP_INDEX);
    }

    private BigDecimal doseTabelada(BigDecimal smp, TargetPh alvo) {
        // Acima do último valor tabelado o solo não requer correção pelo método.
        if (smp.compareTo(SMP_MAXIMO) > 0) {
            return BigDecimal.ZERO;
        }
        if (smp.compareTo(SMP_MINIMO) < 0) {
            throw new AgroCalculationBusinessException(
                    AgroCalculationErrorCode.AGRO_CALCULATION_OUT_OF_RANGE,
                    "Índice SMP " + smp + " está abaixo da faixa da tabela (mínimo 4,4). "
                            + "Solo muito ácido: use o critério de matéria orgânica e alumínio.");
        }

        String chave = smp.setScale(1, MODO).toPlainString();
        BigDecimal[] linha = TABELA_6_2.get(chave);
        if (linha == null) {
            throw new AgroCalculationBusinessException(
                    AgroCalculationErrorCode.AGRO_CALCULATION_OUT_OF_RANGE,
                    "Índice SMP fora da tabela: " + smp);
        }
        return linha[alvo.getColuna()];
    }

    private static Map<String, BigDecimal[]> criarTabela() {
        Map<String, BigDecimal[]> t = new LinkedHashMap<>();
        adicionar(t, "4.4", "15.0", "21.0", "29.0");
        adicionar(t, "4.5", "12.5", "17.3", "24.0");
        adicionar(t, "4.6", "10.9", "15.1", "20.0");
        adicionar(t, "4.7", "9.6", "13.3", "17.5");
        adicionar(t, "4.8", "8.5", "11.9", "15.7");
        adicionar(t, "4.9", "7.7", "10.7", "14.2");
        adicionar(t, "5.0", "6.6", "9.9", "13.3");
        adicionar(t, "5.1", "6.0", "9.1", "12.3");
        adicionar(t, "5.2", "5.3", "8.3", "11.3");
        adicionar(t, "5.3", "4.8", "7.5", "10.4");
        adicionar(t, "5.4", "4.2", "6.8", "9.5");
        adicionar(t, "5.5", "3.7", "6.1", "8.6");
        adicionar(t, "5.6", "3.2", "5.4", "7.8");
        adicionar(t, "5.7", "2.8", "4.8", "7.0");
        adicionar(t, "5.8", "2.3", "4.2", "6.3");
        adicionar(t, "5.9", "2.0", "3.7", "5.6");
        adicionar(t, "6.0", "1.6", "3.2", "4.9");
        adicionar(t, "6.1", "1.3", "2.7", "4.3");
        adicionar(t, "6.2", "1.0", "2.2", "3.7");
        adicionar(t, "6.3", "0.8", "1.8", "3.1");
        adicionar(t, "6.4", "0.6", "1.4", "2.6");
        adicionar(t, "6.5", "0.4", "1.1", "2.1");
        adicionar(t, "6.6", "0.2", "0.8", "1.6");
        adicionar(t, "6.7", "0", "0.5", "1.2");
        adicionar(t, "6.8", "0", "0.3", "0.8");
        adicionar(t, "6.9", "0", "0.2", "0.5");
        return Map.copyOf(t);
    }

    private static void adicionar(Map<String, BigDecimal[]> t, String smp,
            String ph55, String ph60, String ph65) {
        t.put(smp, new BigDecimal[] {
                new BigDecimal(ph55), new BigDecimal(ph60), new BigDecimal(ph65) });
    }
}
