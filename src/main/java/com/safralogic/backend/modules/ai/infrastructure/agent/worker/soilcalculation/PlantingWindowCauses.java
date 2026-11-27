package com.safralogic.backend.modules.ai.infrastructure.agent.worker.soilcalculation;

import com.safralogic.backend.modules.zarc.domain.enums.PlantingWindowStatus;

/** Por que o ZARC não respondeu, em português para a pessoa: o motivo é o mesmo na data avaliada e na janela inteira. */
final class PlantingWindowCauses {

    private PlantingWindowCauses() {
    }

    static String of(PlantingWindowStatus reason) {
        return switch (reason == null ? PlantingWindowStatus.NO_WINDOW : reason) {
            case SOURCE_NOT_LOADED -> "a tabela do ZARC ainda não foi carregada neste ambiente";
            case CROP_NOT_SET -> "o talhão não tem cultura informada; preencha na ficha do talhão";
            case CROP_NOT_ZONED -> "a cultura do talhão não tem zoneamento no sistema";
            case MUNICIPALITY_NOT_FOUND -> "a fazenda não tem cidade, ou o município não consta no zoneamento; "
                    + "confira o cadastro da fazenda";
            case SOIL_DATA_MISSING -> "faltam argila, silte e areia no laudo de solo, ou eles não fecham 100%; "
                    + "revise a análise de solo do talhão";
            case SOIL_NOT_ZONABLE -> "o solo é arenoso demais para ter janela no ZARC";
            case NO_WINDOW -> "o ZARC não indica plantio nenhum para esta cultura neste município e solo";
            case CYCLE_NOT_IN_WINDOW -> "a janela do talhão não tem o grupo de ciclo escolhido na safra";
            case AVAILABLE -> "não foi possível avaliar a data";
        };
    }
}
