package com.safralogic.backend.modules.agrocalculator.domain.service.interpretation;

import static com.safralogic.backend.modules.agrocalculator.domain.model.InterpretationTable.above;
import static com.safralogic.backend.modules.agrocalculator.domain.model.InterpretationTable.below;
import static com.safralogic.backend.modules.agrocalculator.domain.model.InterpretationTable.upTo;

import java.math.BigDecimal;

import com.safralogic.backend.modules.agrocalculator.domain.enums.InterpretationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.model.InterpretationTable;

/**
 * Cerrado: Sousa & Lobato (eds.), Cerrado: correção do solo e adubação, 2ª ed. (Embrapa, 2004;
 * 7ª impressão, 2017), Anexo 6 — Interpretação dos resultados da análise química do solo para
 * culturas anuais. As tabelas 3, 9 e 12 são da camada de 0 a 20 cm; a 4 é do Ca abaixo de 20
 * cm; a 5, do m% em qualquer camada.
 */
public class CerradoInterpretation implements RegionalInterpretation {

    private static final String MANUAL =
            "Cerrado: correção do solo e adubação, 2ª ed. (Sousa & Lobato, eds.; Embrapa Informação Tecnológica, 2004)";

    private static final String BOOK = "Sousa & Lobato (2004), Cerrado: correção do solo e adubação, Anexo 6, ";
    private static final BigDecimal POTASSIUM_CEC_LIMIT = new BigDecimal("4.0");

    private static final InterpretationTable CALCIUM = InterpretationTable.of(BOOK + "Tabela 3",
            InterpretationUnit.CMOLC_DM3, below("Baixo", "1.5"), upTo("Adequado", "7.0"), above("Alto"));
    private static final InterpretationTable CALCIUM_SUBSOIL = InterpretationTable.of(BOOK + "Tabela 4",
            InterpretationUnit.CMOLC_DM3, below("Muito baixo", "0.1"), upTo("Baixo", "0.5"), above("Adequado"));
    private static final InterpretationTable MAGNESIUM = InterpretationTable.of(BOOK + "Tabela 3",
            InterpretationUnit.CMOLC_DM3, below("Baixo", "0.5"), upTo("Adequado", "2.0"), above("Alto"));
    private static final InterpretationTable ALUMINUM_SATURATION = InterpretationTable.of(BOOK + "Tabela 5",
            InterpretationUnit.PERCENT, below("Baixa", "20"), upTo("Alta", "60"), above("Muito alta"));
    private static final InterpretationTable BASE_SATURATION = InterpretationTable.of(BOOK + "Tabela 9",
            InterpretationUnit.PERCENT, upTo("Baixo", "20"), upTo("Médio", "35"), upTo("Adequado", "60"),
            upTo("Alto", "70"), above("Muito alto"));
    private static final InterpretationTable POTASSIUM_LOW_CEC = InterpretationTable.of(
            BOOK + "Tabela 12 (CTC a pH 7 menor que 4 cmolc/dm³)", InterpretationUnit.MG_DM3,
            upTo("Baixo", "15"), upTo("Médio", "30"), upTo("Adequado", "40"), above("Alto"));
    private static final InterpretationTable POTASSIUM_HIGH_CEC = InterpretationTable.of(
            BOOK + "Tabela 12 (CTC a pH 7 igual ou maior que 4 cmolc/dm³)", InterpretationUnit.MG_DM3,
            upTo("Baixo", "25"), upTo("Médio", "50"), upTo("Adequado", "80"), above("Alto"));

    @Override
    public String manual() {
        return MANUAL;
    }

    @Override
    public TableChoice calcium(InterpretationContext context) {
        return TableChoice.use(context.subsoil() ? CALCIUM_SUBSOIL : CALCIUM);
    }

    @Override
    public TableChoice magnesium(InterpretationContext context) {
        return TableChoice.surfaceOnly(context, MAGNESIUM);
    }

    @Override
    public TableChoice potassium(InterpretationContext context) {
        if (context.subsoil()) {
            return TableChoice.unavailable(InterpretationTexts.SURFACE_ONLY);
        }
        if (context.totalCec() == null) {
            return TableChoice.unavailable(InterpretationTexts.NO_TOTAL_CEC);
        }
        return TableChoice.use(context.totalCec().compareTo(POTASSIUM_CEC_LIMIT) < 0
                ? POTASSIUM_LOW_CEC
                : POTASSIUM_HIGH_CEC, InterpretationTexts.MEHLICH_1);
    }

    @Override
    public TableChoice baseSaturation(InterpretationContext context) {
        return TableChoice.surfaceOnly(context, BASE_SATURATION);
    }

    @Override
    public TableChoice aluminumSaturation(InterpretationContext context) {
        return TableChoice.use(ALUMINUM_SATURATION);
    }
}
