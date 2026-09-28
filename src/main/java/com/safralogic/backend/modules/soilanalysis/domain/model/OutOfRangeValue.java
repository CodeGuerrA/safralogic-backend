package com.safralogic.backend.modules.soilanalysis.domain.model;

import java.math.BigDecimal;
import java.util.List;

import com.safralogic.backend.modules.soilanalysis.domain.enums.PlausibleRange;

/**
 * Um valor do laudo fora da faixa plausível. O valor é o que foi gravado, já na
 * unidade canônica; mínimo e máximo são copiados da faixa no momento da
 * conferência, para o aviso gravado continuar coerente se a tabela mudar.
 *
 * suspectedUnits lista, pelo nome, as unidades em que o número impresso cairia
 * dentro da faixa (ReportedUnit para cátions e H+Al, ClayReportedUnit para
 * argila) — é a pista de que a unidade foi lida errada. Vazia quando nenhuma
 * unidade explica o valor, como no pH sem vírgula.
 */
public record OutOfRangeValue(
        PlausibleRange attribute,
        BigDecimal value,
        BigDecimal minimum,
        BigDecimal maximum,
        List<String> suspectedUnits) {

    public static OutOfRangeValue of(PlausibleRange range, BigDecimal value, List<String> suspectedUnits) {
        return new OutOfRangeValue(range, value, range.getMinimum(), range.getMaximum(),
                List.copyOf(suspectedUnits));
    }
}
