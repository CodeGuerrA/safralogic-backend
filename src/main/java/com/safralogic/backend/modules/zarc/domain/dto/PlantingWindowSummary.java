package com.safralogic.backend.modules.zarc.domain.dto;

import java.time.MonthDay;
import java.util.ArrayList;
import java.util.List;

import com.safralogic.backend.modules.zarc.domain.enums.PlantingWindowStatus;
import com.safralogic.backend.modules.zarc.domain.model.Decendio;
import com.safralogic.backend.modules.zarc.domain.model.FieldPlantingWindow;
import com.safralogic.backend.modules.zarc.domain.model.RiskLevel;

/**
 * A janela de plantio do ZARC de um talhão como os outros módulos a recebem: os períodos do ano em que o ZARC indica
 * plantio, com o risco de cada um, por cultura e grupo de ciclo da cultivar. Só texto, números e datas (sem o modelo
 * do domínio). Fora do estado AVAILABLE não há cultura: {@code status} diz o que faltou.
 *
 * <p>
 * Os períodos seguem a convenção dos decêndios da tábua (dec1 = 1 a 10 de janeiro). O último dia do terceiro
 * decêndio de fevereiro conta 28.
 */
public record PlantingWindowSummary(PlantingWindowStatus status, String cropText, String municipality,
        String soilSource, String management, List<Crop> crops) {

    public record Crop(String name, String season, String ordinance, String soilLabel, Integer managementLevel,
            boolean managementLevelAssumed, List<Cycle> cycles) {
    }

    public record Cycle(int cycleCode, String label, List<Period> periods) {
    }

    /** Dias seguidos com o mesmo risco de perda (20, 30 ou 40%). */
    public record Period(MonthDay from, MonthDay to, int riskPercent) {
    }

    public static PlantingWindowSummary of(FieldPlantingWindow window) {
        String municipality = window.municipality() == null ? null
                : window.municipality().name() + "/" + window.municipality().uf();
        return new PlantingWindowSummary(window.status(), window.cropText(), municipality,
                window.soilSource() == null ? null : window.soilSource().name(),
                window.management() == null ? null : window.management().name(),
                window.crops().stream().map(PlantingWindowSummary::crop).toList());
    }

    private static Crop crop(FieldPlantingWindow.CropWindows crop) {
        return new Crop(crop.crop().zarcName(), crop.safra(), crop.ordinance(), crop.soilGroup().label(),
                crop.managementLevel(), crop.managementLevelAssumed(),
                crop.cycles().stream().map(cycle -> new Cycle(cycle.cycleCode(), cycle.cycleLabel(),
                        periods(cycle.risks()))).toList());
    }

    /** Junta os decêndios seguidos de mesmo risco; o decêndio sem indicação (risco 0) corta o período. */
    private static List<Period> periods(List<RiskLevel> risks) {
        List<Period> periods = new ArrayList<>();
        int start = -1;
        for (int i = 0; i <= risks.size(); i++) {
            boolean continues = i < risks.size() && start >= 0 && risks.get(i) == risks.get(start)
                    && risks.get(i) != RiskLevel.NONE;
            if (start >= 0 && !continues) {
                periods.add(new Period(Decendio.firstDay(start + 1), Decendio.lastDay(i),
                        risks.get(start).percent()));
                start = -1;
            }
            if (start < 0 && i < risks.size() && risks.get(i) != RiskLevel.NONE) {
                start = i;
            }
        }
        return periods;
    }
}
