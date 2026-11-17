package com.safralogic.backend.modules.zarc.domain.model;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import com.safralogic.backend.modules.zarc.domain.dto.PlantingEvaluation;
import com.safralogic.backend.modules.zarc.domain.enums.PlantingEvaluationStatus;
import com.safralogic.backend.modules.zarc.domain.enums.PlantingWindowStatus;

/**
 * A janela de plantio de um talhão: o que a tela mostra. Só {@code AVAILABLE} traz culturas com decêndios;
 * nos demais estados o {@code status} diz o que faltou e {@code soilOptions} deixa o técnico informar o solo
 * (vazio em SOIL_NOT_ZONABLE: o solo não tem grupo no ZARC, escolher outro não resolve). Em SOIL_DATA_MISSING,
 * {@code soilDataGap} diz o que falta do laudo; nos demais estados é nulo.
 *
 * {@code availableWaterSource} e {@code claySource} dizem de qual laudo veio cada dado do grupo de solo (a água
 * disponível, das três frações de 0 a 40 cm, e a argila de 0 a 50 cm); só vêm quando o grupo é do laudo
 * ({@code LAB_REPORT}), e podem ser laudos diferentes.
 */
public record FieldPlantingWindow(
        PlantingWindowStatus status,
        String cropText,
        ZarcMunicipality municipality,
        SoilSource soilSource,
        List<CropWindows> crops,
        List<SoilGroup> soilOptions,
        PlantingManagement management,
        List<PlantingManagement> managementOptions,
        SoilDataGap soilDataGap,
        ReportSource availableWaterSource,
        ReportSource claySource) {

    /** Sem a origem dos dados do laudo: o solo é informado, salvo, ou a janela nem chegou ao solo. */
    public FieldPlantingWindow(PlantingWindowStatus status, String cropText, ZarcMunicipality municipality,
            SoilSource soilSource, List<CropWindows> crops, List<SoilGroup> soilOptions,
            PlantingManagement management, List<PlantingManagement> managementOptions, SoilDataGap soilDataGap) {
        this(status, cropText, municipality, soilSource, crops, soilOptions, management, managementOptions,
                soilDataGap, null, null);
    }

    /** De onde veio o grupo de solo usado. */
    public enum SoilSource {
        /** Calculado do laudo de solo do talhão (camada de 0 a 40 cm para a classe AD, 0 a 50 cm para o tipo por argila). */
        LAB_REPORT,
        /** Escolhido pelo técnico na tela. */
        INFORMED,
        /** Escolhido pelo técnico e salvo no talhão; vale quando o laudo não resolve. */
        SAVED
    }

    /** O que falta do laudo para saber o grupo de solo, quando o status é SOIL_DATA_MISSING. */
    public enum SoilDataGap {
        /** Nenhum laudo do talhão traz a argila (sem laudo, ou amostras ainda sem ligação ao talhão). */
        NO_LAB_TEXTURE,
        /** O laudo traz a argila, mas não o silte e a areia que a classe AD pede (IN SPA/MAPA nº 1/2022). */
        MISSING_FRACTIONS
    }

    /**
     * O laudo de onde veio um dado do solo: o id, o nome do arquivo e o dia impresso pelo laboratório (nulo quando o
     * PDF não traz a data).
     */
    public record ReportSource(Long soilAnalysisId, String fileName, LocalDate reportDate) {
    }

    /**
     * A janela de uma cultura do ZARC, com uma linha por ciclo de cultivar. {@code managementLevel} é o NM aplicado
     * (nulo quando a tábua não tem nível para a cultura), {@code managementLevels} os NM que existem para esta
     * combinação (vazia sem nível) e {@code managementLevelAssumed} diz que ninguém pediu o NM e o sistema aplicou o
     * menor existente (NM1, o mais restritivo e o padrão do programa na subvenção do PSR).
     */
    public record CropWindows(ZarcCrop crop, String safra, String ordinance, SoilGroup soilGroup,
            Integer managementLevel, List<Integer> managementLevels, boolean managementLevelAssumed,
            List<CycleWindow> cycles) {
    }

    public record CycleWindow(int cycleCode, String cycleLabel, List<RiskLevel> risks) {
    }

    /** Sem janela e antes de saber o manejo (cultura, município ou tábua faltando). */
    public static FieldPlantingWindow without(PlantingWindowStatus status, String cropText,
            ZarcMunicipality municipality, List<SoilGroup> soilOptions) {
        return without(status, cropText, municipality, soilOptions, null, List.of());
    }

    /** Sem janela, mas com o manejo pedido e os que a tábua tem para a cultura no município. */
    public static FieldPlantingWindow without(PlantingWindowStatus status, String cropText,
            ZarcMunicipality municipality, List<SoilGroup> soilOptions, PlantingManagement management,
            List<PlantingManagement> managementOptions) {
        return without(status, cropText, municipality, soilOptions, management, managementOptions, null);
    }

    /** Sem janela, com o que falta do laudo (só em SOIL_DATA_MISSING). */
    public static FieldPlantingWindow without(PlantingWindowStatus status, String cropText,
            ZarcMunicipality municipality, List<SoilGroup> soilOptions, PlantingManagement management,
            List<PlantingManagement> managementOptions, SoilDataGap soilDataGap) {
        return new FieldPlantingWindow(status, cropText, municipality, null, List.of(), soilOptions, management,
                managementOptions, soilDataGap);
    }

    /**
     * A regra única de "esta data está na janela?": o decêndio da data na linha do grupo de ciclo da cultivar. Risco 0
     * é fora do zoneamento. A tela (ao vivo), o plano da safra e o retrato da operação chegam todos aqui, e por isso
     * respondem igual.
     */
    public PlantingEvaluation evaluate(LocalDate date, int cultivarCycleCode) {
        String managementName = management == null ? null : management.name();
        if (status != PlantingWindowStatus.AVAILABLE) {
            return PlantingEvaluation.unavailable(date, status, managementName, cultivarCycleCode);
        }
        Optional<Match> match = crops.stream()
                .flatMap(crop -> crop.cycles().stream()
                        .filter(cycle -> cycle.cycleCode() == cultivarCycleCode)
                        .map(cycle -> new Match(crop, cycle)))
                .findFirst();
        if (match.isEmpty()) {
            return PlantingEvaluation.unavailable(date, PlantingWindowStatus.CYCLE_NOT_IN_WINDOW, managementName,
                    cultivarCycleCode);
        }

        int decendio = Decendio.of(date);
        RiskLevel risk = match.get().cycle().risks().get(decendio - 1);
        CropWindows crop = match.get().crop();
        PlantingEvaluationStatus verdict = risk == RiskLevel.NONE ? PlantingEvaluationStatus.OUT_OF_WINDOW
                : PlantingEvaluationStatus.IN_WINDOW;
        return new PlantingEvaluation(verdict, date, decendio, risk.percent(), crop.ordinance(), crop.safra(),
                cultivarCycleCode, managementName, crop.managementLevel(), crop.managementLevelAssumed(), null);
    }

    private record Match(CropWindows crop, CycleWindow cycle) {
    }
}
