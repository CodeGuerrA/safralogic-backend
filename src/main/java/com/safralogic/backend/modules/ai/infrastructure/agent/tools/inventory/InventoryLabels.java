package com.safralogic.backend.modules.ai.infrastructure.agent.tools.inventory;

import com.safralogic.backend.modules.inventory.domain.enums.InputCategory;
import com.safralogic.backend.modules.inventory.domain.enums.InventoryUnit;
import com.safralogic.backend.modules.inventory.domain.enums.MovementType;
import com.safralogic.backend.modules.inventory.domain.enums.StockStatus;

/** Os nomes em português do estoque, como a tela os escreve: a situação sempre em texto, nunca só um código. */
final class InventoryLabels {

    private InventoryLabels() {
    }

    static String status(StockStatus status) {
        return switch (status) {
            case OK -> "Em dia";
            case BELOW_MINIMUM -> "Abaixo do mínimo";
            case OUT_OF_STOCK -> "Sem estoque";
        };
    }

    static String category(InputCategory category) {
        return switch (category) {
            case SEED -> "Semente";
            case FERTILIZER -> "Adubo";
            case SOIL_CORRECTIVE -> "Corretivo de solo";
            case PESTICIDE -> "Defensivo";
            case OTHER -> "Outro";
        };
    }

    static String unit(InventoryUnit unit) {
        return switch (unit) {
            case KG -> "kg";
            case T -> "t";
            case L -> "L";
            case BAG -> "saco";
            case UNIT -> "unidade";
        };
    }

    static String movement(MovementType type) {
        return switch (type) {
            case ENTRY -> "Entrada";
            case OUTPUT -> "Saída (operação)";
            case ADJUSTMENT -> "Ajuste de inventário";
            case REVERSAL -> "Estorno";
        };
    }
}
