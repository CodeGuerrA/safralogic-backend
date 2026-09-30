package com.safralogic.backend.modules.agrocalculator.domain.service.interpretation;

import java.util.List;

import com.safralogic.backend.modules.agrocalculator.domain.model.InterpretationTable;

/** A tabela que o manual da região usa para o atributo, ou o motivo de não haver uma. */
public sealed interface TableChoice {

    record Use(InterpretationTable table, List<String> assumptions) implements TableChoice {

        public Use {
            assumptions = List.copyOf(assumptions);
        }
    }

    record Unavailable(String reason) implements TableChoice {
    }

    static TableChoice use(InterpretationTable table, String... assumptions) {
        return new Use(table, List.of(assumptions));
    }

    static TableChoice unavailable(String reason) {
        return new Unavailable(reason);
    }

    /** A tabela do manual é da camada de 0 a 20 cm: numa camada de subsolo não há classe. */
    static TableChoice surfaceOnly(InterpretationContext context, InterpretationTable table, String... assumptions) {
        return context.subsoil() ? unavailable(InterpretationTexts.SURFACE_ONLY) : use(table, assumptions);
    }
}
