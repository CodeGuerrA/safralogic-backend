package com.safralogic.backend.modules.zarc.api.dto.response;

import java.util.List;
import java.util.Objects;

import com.safralogic.backend.modules.zarc.domain.dto.FieldPlantingView;
import com.safralogic.backend.modules.zarc.domain.enums.PlantingWindowStatus;
import com.safralogic.backend.modules.zarc.domain.model.FieldPlantingWindow;
import com.safralogic.backend.modules.zarc.domain.model.PlantingManagement;
import com.safralogic.backend.modules.zarc.domain.model.RiskLevel;
import com.safralogic.backend.modules.zarc.domain.model.SoilGroup;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Janela de plantio do ZARC de um talhão")
public record PlantingWindowResponse(
        @Schema(description = "AVAILABLE traz as culturas; os outros estados dizem o que faltou") PlantingWindowStatus status,
        @Schema(description = "Cultura como está no talhão") String cropText,
        MunicipalityResponse municipality,
        @Schema(description = "LAB_REPORT (calculado do laudo) ou INFORMED (escolhido pelo técnico)") String soilSource,
        List<CropWindowResponse> crops,
        @Schema(description = "Grupos de solo que a tábua tem para a cultura neste município, para o técnico escolher") List<SoilGroupResponse> soilOptions,
        @Schema(description = "Manejo aplicado: SEQUEIRO ou IRRIGADO; nulo quando a tábua não chegou a ser consultada") String management,
        @Schema(description = "Manejos que a tábua tem para a cultura neste município") List<String> managementOptions,
        @Schema(description = "NM que existem para esta combinação (união das culturas); vazia quando a tábua não tem nível") List<Integer> managementLevels,
        @Schema(description = "NM aplicado (1 a 4); nulo quando a tábua não tem nível") Integer managementLevel,
        @Schema(description = "Verdadeiro quando ninguém pediu o NM e o sistema aplicou o menor existente (NM1, o padrão do programa)") boolean managementLevelAssumed,
        @Schema(description = "Perfil ZARC do talhão (manejo e NM salvos); saved falso quando ainda não foi salvo", nullable = true) ZarcProfileResponse profile,
        @Schema(description = "Plano de plantio da safra em andamento, com o veredito do ZARC; ausente sem safra ativa ou sem plano", nullable = true) PlantingPlanResponse plan,
        @Schema(description = "Em SOIL_DATA_MISSING, o que falta do laudo: NO_LAB_TEXTURE (nenhum laudo do talhão traz a argila) ou MISSING_FRACTIONS (o laudo traz a argila, mas não o silte e a areia); nulo nos demais casos", nullable = true) String soilDataGap) {

    public record MunicipalityResponse(long ibgeCode, String name, String uf) {
    }

    public record SoilGroupResponse(int code, String label) {
    }

    @Schema(description = "Janela de uma cultura do ZARC, com uma linha por ciclo")
    public record CropWindowResponse(
            @Schema(description = "Nome da cultura na tábua do ZARC") String crop,
            @Schema(description = "Ano-safra da tábua, ou PERENE") String safra,
            @Schema(description = "Portaria que publicou a janela") String ordinance,
            SoilGroupResponse soilGroup,
            @Schema(description = "NM aplicado a esta cultura; nulo quando a tábua não tem nível para ela") Integer managementLevel,
            @Schema(description = "NM que a tábua tem para esta cultura, solo e manejo; vazia sem nível") List<Integer> managementLevels,
            boolean managementLevelAssumed,
            List<CycleResponse> cycles) {
    }

    @Schema(description = "Risco de cada um dos 36 decêndios: 0 sem indicação, 20, 30 ou 40. Convenção do sistema: dec1 é 1 a 10 de janeiro (o dicionário do MAPA não diz as datas)")
    public record CycleResponse(int cycleCode, String cycleLabel, List<Integer> decendios) {
    }

    public static PlantingWindowResponse from(FieldPlantingView view) {
        PlantingWindowResponse base = from(view.window());
        ZarcProfileResponse profile = new ZarcProfileResponse(view.profile().management().name(),
                view.profile().managementLevel(),
                view.profile().soilGroup() == null ? null : view.profile().soilGroup().code(), view.profile().saved());
        PlantingPlanResponse plan = view.plan()
                .map(seasonPlan -> PlantingPlanResponse.from(seasonPlan.cycleId(), seasonPlan.plan(),
                        seasonPlan.evaluation()))
                .orElse(null);
        return new PlantingWindowResponse(base.status(), base.cropText(), base.municipality(), base.soilSource(),
                base.crops(), base.soilOptions(), base.management(), base.managementOptions(), base.managementLevels(),
                base.managementLevel(), base.managementLevelAssumed(), profile, plan, base.soilDataGap());
    }

    public static PlantingWindowResponse from(FieldPlantingWindow window) {
        return new PlantingWindowResponse(
                window.status(),
                window.cropText(),
                window.municipality() == null ? null : new MunicipalityResponse(window.municipality().ibgeCode(),
                        window.municipality().name(), window.municipality().uf()),
                window.soilSource() == null ? null : window.soilSource().name(),
                window.crops().stream().map(PlantingWindowResponse::toCropWindow).toList(),
                window.soilOptions().stream().map(PlantingWindowResponse::toSoilGroup).toList(),
                window.management() == null ? null : window.management().name(),
                window.managementOptions().stream().map(PlantingManagement::name).toList(),
                window.crops().stream().flatMap(crop -> crop.managementLevels().stream()).distinct().sorted().toList(),
                window.crops().stream().map(FieldPlantingWindow.CropWindows::managementLevel).filter(Objects::nonNull)
                        .findFirst().orElse(null),
                window.crops().stream().anyMatch(FieldPlantingWindow.CropWindows::managementLevelAssumed), null, null,
                window.soilDataGap() == null ? null : window.soilDataGap().name());
    }

    private static CropWindowResponse toCropWindow(FieldPlantingWindow.CropWindows crop) {
        return new CropWindowResponse(crop.crop().zarcName(), crop.safra(), crop.ordinance(),
                toSoilGroup(crop.soilGroup()), crop.managementLevel(), crop.managementLevels(),
                crop.managementLevelAssumed(),
                crop.cycles().stream().map(cycle -> new CycleResponse(cycle.cycleCode(), cycle.cycleLabel(),
                        cycle.risks().stream().map(RiskLevel::percent).toList())).toList());
    }

    private static SoilGroupResponse toSoilGroup(SoilGroup group) {
        return new SoilGroupResponse(group.code(), group.label());
    }
}
