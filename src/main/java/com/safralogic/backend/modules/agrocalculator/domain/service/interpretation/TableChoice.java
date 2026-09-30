package com.safralogic.backend.modules.agrocalculator.domain.service.interpretation;

import java.math.BigDecimal;
import java.util.List;

import com.safralogic.backend.modules.agrocalculator.domain.enums.ReportedExtractor;

import com.safralogic.backend.modules.agrocalculator.domain.model.InterpretationTable;

/** A tabela que o manual da região usa para o atributo, ou o motivo de não haver uma. */
public sealed interface TableChoice {

    /**
     * valueOverride, quando não nulo, é o número que a região compara no lugar do teor da
     * camada: o S do Cerrado (média de 0-20 e 20-40 cm) e o P Mehlich-3 do RS e SC (convertido
     * em equivalente Mehlich-1 pela equação do manual).
     */
    record Use(InterpretationTable table, List<String> assumptions, BigDecimal valueOverride) implements TableChoice {

        public Use {
            assumptions = List.copyOf(assumptions);
        }
    }

    record Unavailable(String reason) implements TableChoice {
    }

    static TableChoice use(InterpretationTable table, String... assumptions) {
        return new Use(table, List.of(assumptions), null);
    }

    static TableChoice useValue(InterpretationTable table, BigDecimal value, String... assumptions) {
        return new Use(table, List.of(assumptions), value);
    }

    static TableChoice unavailable(String reason) {
        return new Unavailable(reason);
    }

    /**
     * K numa tabela de Mehlich-1: extrator dito Mehlich-1 classifica sem premissa; não dito (ou
     * camada lida antes da EXT-07) classifica com a premissa; outro extrator fica sem classe.
     */
    static TableChoice mehlich1Potassium(InterpretationContext context, InterpretationTable table) {
        ReportedExtractor extractor = context.extended().potassiumMethod();
        if (extractor == ReportedExtractor.MEHLICH_1) {
            return use(table);
        }
        if (extractor == null || extractor == ReportedExtractor.UNKNOWN) {
            return use(table, InterpretationTexts.MEHLICH_1);
        }
        return unavailable(InterpretationTexts.potassiumOtherExtractor(extractor));
    }

    /** O extrator do P que a camada registrou; nulo (camada antiga) conta como não informado. */
    static ReportedExtractor phosphorusExtractor(InterpretationContext context) {
        ReportedExtractor extractor = context.extended().phosphorusMethod();
        return extractor == null ? ReportedExtractor.UNKNOWN : extractor;
    }

    /** A tabela do manual é da camada de 0 a 20 cm: numa camada de subsolo não há classe. */
    static TableChoice surfaceOnly(InterpretationContext context, InterpretationTable table, String... assumptions) {
        return context.subsoil() ? unavailable(InterpretationTexts.SURFACE_ONLY) : use(table, assumptions);
    }
}
