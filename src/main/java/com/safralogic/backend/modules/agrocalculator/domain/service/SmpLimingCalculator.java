package com.safralogic.backend.modules.agrocalculator.domain.service;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.Map;

import com.safralogic.backend.modules.agrocalculator.application.exception.AgroCalculationBusinessException;
import com.safralogic.backend.modules.agrocalculator.domain.dto.SmpLimingDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgroCalculationErrorCode;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;
import com.safralogic.backend.modules.agrocalculator.domain.enums.TargetPh;
import com.safralogic.backend.modules.agrocalculator.domain.model.AgronomicRounding;
import com.safralogic.backend.modules.agrocalculator.domain.model.LimeApplication;
import com.safralogic.backend.modules.agrocalculator.domain.model.SmpLiming;

/**
 * Necessidade de calcário pelo índice SMP — método oficial do RS e de SC.
 *
 * A dose não é fórmula: é tabelada. Os valores abaixo são a Tabela 5.2 do
 * Manual de Calagem e Adubação para os Estados do RS e de SC (CQFS-RS/SC,
 * 11. ed., 2016, p. 70), transcrita na íntegra — os mesmos valores da Tabela
 * 6.2 da 10. ed. (2004). Cada linha traz a dose para pH em água 5,5, 6,0 e
 * 6,5, sempre com PRNT 100%.
 *
 * A primeira linha do manual é "≤ 4,4": vale para todo índice até 4,4. A
 * última (7,1) já é zero nas três colunas, então acima dela não há calcário a
 * indicar pelo método.
 */
public class SmpLimingCalculator {

    /** Tabela 5.2 do manual: índice SMP -> dose (t/ha, PRNT 100%) para pH 5,5 / 6,0 / 6,5. */
    private static final Map<String, BigDecimal[]> SMP_TABLE = buildTable();

    private static final BigDecimal SMP_MIN = new BigDecimal("4.4");
    private static final BigDecimal SMP_MAX = new BigDecimal("7.1");
    /**
     * Manual 2016, p. 71: solos com baixo poder tampão (arenosos e/ou pobres em
     * matéria orgânica), "geralmente com índice SMP maior que 6,3", podem ter a
     * dose subestimada pela tabela.
     */
    private static final BigDecimal LOW_BUFFER_SMP_THRESHOLD = new BigDecimal("6.3");
    private static final String LOW_BUFFER_WARNING =
            "Índice SMP acima de 6,3: se o solo for arenoso ou pobre em matéria orgânica, a "
                    + "tabela pode subestimar a dose. Nesses solos o manual indica calcular pela "
                    + "matéria orgânica e pelo Al trocável.";
    /**
     * Tabela 5.3 do manual: no plantio direto consolidado, sem restrição na camada
     * de 10-20 cm, a dose é ¼ da indicada pelo SMP para pH 6,0, em superfície e
     * limitada a 5 t/ha (PRNT 100%). A proporção da profundidade não substitui
     * essa regra, então quem reduz a profundidade no SMP é avisado.
     */
    private static final String NO_TILL_WARNING =
            "Profundidade menor que 20 cm: no plantio direto consolidado, sem restrição na "
                    + "camada de 10-20 cm, o manual RS/SC indica ¼ da dose do SMP para pH em água 6,0, "
                    + "aplicada em superfície e limitada a 5 t/ha (PRNT 100%), e não a proporção da "
                    + "profundidade (Tabela 5.3). Não aplicar quando V for 65% ou mais e a saturação "
                    + "por Al menor que 10%.";
    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");
    private static final MathContext PRECISION = MathContext.DECIMAL64;
    private static final int SCALE = 2;
    private static final RoundingMode MODE = AgronomicRounding.MODE;

    public SmpLiming calculate(SmpLimingDomainRequest request) {
        BigDecimal smp = request.smpIndex();
        TargetPh target = request.targetPh();
        BigDecimal prnt = request.limestonePrnt();

        if (smp == null || target == null) {
            throw new AgroCalculationBusinessException(
                    AgroCalculationErrorCode.AGRO_CALCULATION_MISSING_VALUE,
                    "Índice SMP e pH desejado são obrigatórios");
        }
        if (prnt == null || prnt.signum() <= 0) {
            throw new AgroCalculationBusinessException(
                    AgroCalculationErrorCode.AGRO_CALCULATION_OUT_OF_RANGE,
                    "O PRNT do calcário deve ser maior que zero");
        }

        BigDecimal tabulatedDose = tabulatedDose(smp, target);
        // Precisão plena até o fim: arredondar o fator antes da conta deslocava a dose
        // (6,3 t/ha com PRNT 138 dava 4,56 em vez de 4,57).
        BigDecimal correctionFactor = ONE_HUNDRED.divide(prnt, PRECISION);
        BigDecimal referenceDose = tabulatedDose.multiply(correctionFactor, PRECISION);
        LimeApplication application = request.application() == null
                ? LimeApplication.standard()
                : request.application();
        BigDecimal dose = application.apply(referenceDose).setScale(SCALE, MODE);

        BigDecimal total = request.areaHectares() == null ? null
                : dose.multiply(request.areaHectares()).setScale(SCALE, MODE);

        return new SmpLiming(smp, target, tabulatedDose, prnt, correctionFactor.setScale(SCALE, MODE),
                referenceDose.setScale(SCALE, MODE), application, dose, total, lowBufferWarning(smp),
                noTillWarning(application), AgronomicMethod.LIMING_SMP_INDEX);
    }

    private static String noTillWarning(LimeApplication application) {
        return application.shallowerThanReference() ? NO_TILL_WARNING : null;
    }

    private static String lowBufferWarning(BigDecimal smp) {
        return smp.compareTo(LOW_BUFFER_SMP_THRESHOLD) > 0 ? LOW_BUFFER_WARNING : null;
    }

    private BigDecimal tabulatedDose(BigDecimal smp, TargetPh target) {
        // A última linha (7,1) já é zero: acima dela o método não indica calcário.
        if (smp.compareTo(SMP_MAX) > 0) {
            return BigDecimal.ZERO;
        }
        // A primeira linha do manual é "≤ 4,4", não um limite de validade.
        BigDecimal indexInTable = smp.max(SMP_MIN);

        String key = indexInTable.setScale(1, MODE).toPlainString();
        BigDecimal[] row = SMP_TABLE.get(key);
        if (row == null) {
            throw new AgroCalculationBusinessException(
                    AgroCalculationErrorCode.AGRO_CALCULATION_OUT_OF_RANGE,
                    "Índice SMP fora da tabela: " + smp);
        }
        return row[target.getColumn()];
    }

    private static Map<String, BigDecimal[]> buildTable() {
        Map<String, BigDecimal[]> t = new LinkedHashMap<>();
        addRow(t, "4.4", "15.0", "21.0", "29.0");
        addRow(t, "4.5", "12.5", "17.3", "24.0");
        addRow(t, "4.6", "10.9", "15.1", "20.0");
        addRow(t, "4.7", "9.6", "13.3", "17.5");
        addRow(t, "4.8", "8.5", "11.9", "15.7");
        addRow(t, "4.9", "7.7", "10.7", "14.2");
        addRow(t, "5.0", "6.6", "9.9", "13.3");
        addRow(t, "5.1", "6.0", "9.1", "12.3");
        addRow(t, "5.2", "5.3", "8.3", "11.3");
        addRow(t, "5.3", "4.8", "7.5", "10.4");
        addRow(t, "5.4", "4.2", "6.8", "9.5");
        addRow(t, "5.5", "3.7", "6.1", "8.6");
        addRow(t, "5.6", "3.2", "5.4", "7.8");
        addRow(t, "5.7", "2.8", "4.8", "7.0");
        addRow(t, "5.8", "2.3", "4.2", "6.3");
        addRow(t, "5.9", "2.0", "3.7", "5.6");
        addRow(t, "6.0", "1.6", "3.2", "4.9");
        addRow(t, "6.1", "1.3", "2.7", "4.3");
        addRow(t, "6.2", "1.0", "2.2", "3.7");
        addRow(t, "6.3", "0.8", "1.8", "3.1");
        addRow(t, "6.4", "0.6", "1.4", "2.6");
        addRow(t, "6.5", "0.4", "1.1", "2.1");
        addRow(t, "6.6", "0.2", "0.8", "1.6");
        addRow(t, "6.7", "0", "0.5", "1.2");
        addRow(t, "6.8", "0", "0.3", "0.8");
        addRow(t, "6.9", "0", "0.2", "0.5");
        addRow(t, "7.0", "0", "0", "0.2");
        addRow(t, "7.1", "0", "0", "0");
        return Map.copyOf(t);
    }

    private static void addRow(Map<String, BigDecimal[]> t, String smp,
            String ph55, String ph60, String ph65) {
        t.put(smp, new BigDecimal[] {
                new BigDecimal(ph55), new BigDecimal(ph60), new BigDecimal(ph65) });
    }
}
