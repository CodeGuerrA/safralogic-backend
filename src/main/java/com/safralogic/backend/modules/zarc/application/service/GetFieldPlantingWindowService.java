package com.safralogic.backend.modules.zarc.application.service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.farm.application.facade.FarmReader;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.field.domain.dto.FieldSummary;
import com.safralogic.backend.modules.zarc.domain.enums.PlantingWindowStatus;
import com.safralogic.backend.modules.zarc.domain.model.CultivarCycle;
import com.safralogic.backend.modules.zarc.domain.model.FieldPlantingWindow;
import com.safralogic.backend.modules.zarc.domain.model.FieldPlantingWindow.CropWindows;
import com.safralogic.backend.modules.zarc.domain.model.FieldPlantingWindow.CycleWindow;
import com.safralogic.backend.modules.zarc.domain.model.FieldPlantingWindow.ReportSource;
import com.safralogic.backend.modules.zarc.domain.model.FieldPlantingWindow.SoilSource;
import com.safralogic.backend.modules.zarc.domain.model.PlantingManagement;
import com.safralogic.backend.modules.zarc.domain.model.PlantingWindow;
import com.safralogic.backend.modules.zarc.domain.model.SoilGroup;
import com.safralogic.backend.modules.zarc.domain.model.SoilTexture;
import com.safralogic.backend.modules.zarc.domain.model.ZarcCrop;
import com.safralogic.backend.modules.zarc.domain.model.ZarcFieldProfile;
import com.safralogic.backend.modules.zarc.domain.model.ZarcMunicipality;
import com.safralogic.backend.modules.zarc.domain.port.ZarcWindowQueryPort;
import com.safralogic.backend.modules.zarc.domain.service.SoilGroupClassifier;

import lombok.RequiredArgsConstructor;

/**
 * A janela de plantio do ZARC de um talhão: cultura do talhão, município da fazenda e grupo de solo do laudo.
 *
 * Nada é inventado: faltou cultura, município ou solo, o estado diz qual e a tela pede ao técnico. A posse do
 * talhão é conferida pelo {@link FieldZarcContextResolver} (404 para o de outra conta) antes de qualquer consulta.
 * Manejo e nível de manejo pedidos valem; sem pedido, vale o perfil salvo do talhão; sem perfil, sequeiro e o NM
 * assumido pela tábua. O grupo de solo vale nesta ordem: o da consulta, o do laudo que gera janela, o salvo no perfil.
 */
@Service
@RequiredArgsConstructor
public class GetFieldPlantingWindowService {

    private final FarmReader farmReader;
    private final FieldSoilTextureResolver soilTextureResolver;
    private final ZarcWindowQueryPort queryPort;

    /**
     * A janela sobre um contexto já resolvido (quem precisa também do perfil e do plano não lê o talhão duas vezes).
     *
     * @param informedSoil grupo escolhido pelo técnico; nulo para usar o do laudo
     * @param management manejo pedido; nulo vale o do perfil salvo, ou sequeiro
     * @param managementLevel NM 1 a 4 pedido; nulo aplica o menor que a tábua tem (NM1) e marca como assumido
     */
    @Transactional(readOnly = true)
    public FieldPlantingWindow execute(FieldZarcContext context, String userId, SoilGroup informedSoil,
            PlantingManagement management, Integer managementLevel) {
        FieldSummary field = context.field();
        Long fieldId = field.fieldId();
        PlantingManagement wanted = management != null ? management
                : context.savedProfile().map(ZarcFieldProfile::management).orElse(PlantingManagement.SEQUEIRO);
        // O nível do perfil só vale com o manejo do perfil: pedir outro manejo na consulta não herda o NM dele.
        Integer level = managementLevel != null ? managementLevel
                : context.savedProfile().filter(profile -> profile.management() == wanted)
                        .map(ZarcFieldProfile::managementLevel).orElse(null);
        String cropText = field.currentCrop();

        if (!queryPort.hasData()) {
            return FieldPlantingWindow.without(PlantingWindowStatus.SOURCE_NOT_LOADED, cropText, null, List.of());
        }
        if (cropText == null || cropText.isBlank()) {
            return FieldPlantingWindow.without(PlantingWindowStatus.CROP_NOT_SET, null, null, List.of());
        }
        List<ZarcCrop> crops = ZarcCrop.resolve(cropText);
        if (crops.isEmpty()) {
            return FieldPlantingWindow.without(PlantingWindowStatus.CROP_NOT_ZONED, cropText, null, List.of());
        }

        Farm farm = farmReader.findFarmById(field.farmId(), userId);
        Optional<ZarcMunicipality> municipality = findMunicipality(farm);
        if (municipality.isEmpty()) {
            return FieldPlantingWindow.without(PlantingWindowStatus.MUNICIPALITY_NOT_FOUND, cropText, null,
                    List.of());
        }

        List<PlantingWindow> windows = queryPort.findLatestWindows(municipality.get().ibgeCode(), crops);
        List<PlantingWindow> ofManagement = windows.stream().filter(window -> window.management() == wanted)
                .toList();
        Outcome outcome = new Outcome(cropText, municipality.get(), distinctSoilGroups(ofManagement), wanted,
                distinctManagements(windows));
        if (ofManagement.isEmpty()) {
            return outcome.without(PlantingWindowStatus.NO_WINDOW);
        }

        if (informedSoil != null) {
            List<CropWindows> informed = buildCropWindows(crops, ofManagement, Set.of(informedSoil), level);
            return informed.isEmpty() ? soilWithoutWindow(Optional.empty(), outcome, false)
                    : available(outcome, SoilSource.INFORMED, informed);
        }

        Optional<SoilTexture> texture = soilTextureResolver.resolve(fieldId, userId);
        Set<SoilGroup> labGroups = texture.<Set<SoilGroup>>map(SoilGroupClassifier::classify).orElse(Set.of());
        List<CropWindows> labWindows = buildCropWindows(crops, ofManagement, labGroups, level);
        if (!labWindows.isEmpty()) {
            return available(outcome, SoilSource.LAB_REPORT, labWindows, texture.map(SoilTexture::availableWaterSource),
                    texture.map(SoilTexture::claySource));
        }
        // Solo arenoso demais não tem janela e escolher outro grupo não é o caminho: o salvo não passa por cima disso.
        if (texture.filter(SoilGroupClassifier::isNotZonable).isEmpty()) {
            Optional<SoilGroup> savedSoil = context.savedProfile().map(ZarcFieldProfile::soilGroup);
            List<CropWindows> savedWindows = savedSoil.map(soil -> buildCropWindows(crops, ofManagement, Set.of(soil), level))
                    .orElse(List.of());
            if (!savedWindows.isEmpty()) {
                return available(outcome, SoilSource.SAVED, savedWindows);
            }
            if (savedSoil.isPresent()) {
                // O técnico já escolheu e a tábua desta cultura não tem linha do grupo: não é falta de dado.
                return outcome.without(PlantingWindowStatus.NO_WINDOW);
            }
        }
        boolean soilDataMissing = labGroups.isEmpty() || lacksFractionsForTable(texture, labGroups, outcome);
        return soilWithoutWindow(texture, outcome, soilDataMissing);
    }

    private static FieldPlantingWindow available(Outcome outcome, SoilSource source, List<CropWindows> cropWindows) {
        return available(outcome, source, cropWindows, Optional.empty(), Optional.empty());
    }

    /** O laudo de cada dado do solo só acompanha o grupo que veio do laudo; solo informado ou salvo não tem. */
    private static FieldPlantingWindow available(Outcome outcome, SoilSource source, List<CropWindows> cropWindows,
            Optional<ReportSource> availableWaterSource, Optional<ReportSource> claySource) {
        return new FieldPlantingWindow(PlantingWindowStatus.AVAILABLE, outcome.cropText(), outcome.municipality(),
                source, cropWindows, outcome.soilOptions(), outcome.management(), outcome.managementOptions(), null,
                availableWaterSource.orElse(null), claySource.orElse(null));
    }

    /** O que já se sabe da resposta quando a tábua foi lida: serve para montar qualquer estado sem janela. */
    private record Outcome(String cropText, ZarcMunicipality municipality, List<SoilGroup> soilOptions,
            PlantingManagement management, List<PlantingManagement> managementOptions) {

        FieldPlantingWindow without(PlantingWindowStatus status) {
            return FieldPlantingWindow.without(status, cropText, municipality, soilOptions, management,
                    managementOptions);
        }

        FieldPlantingWindow missingSoilData(FieldPlantingWindow.SoilDataGap gap) {
            return FieldPlantingWindow.without(PlantingWindowStatus.SOIL_DATA_MISSING, cropText, municipality,
                    soilOptions, management, managementOptions, gap);
        }

        FieldPlantingWindow withoutSoilOptions(PlantingWindowStatus status) {
            return FieldPlantingWindow.without(status, cropText, municipality, List.of(), management,
                    managementOptions);
        }
    }

    /**
     * Sem janela para o solo do laudo. Solo arenoso demais (argila abaixo de 10% ou AD abaixo de 0,34) não tem tipo
     * nem classe no ZARC: SOIL_NOT_ZONABLE, sem opções, porque escolher outro grupo não é o caminho (IN SPA/MAPA
     * nº 2/2021 e nº 1/2022). Sem esse sinal, laudo ausente ou incompleto é SOIL_DATA_MISSING, com as opções da
     * tábua para o técnico escolher; e, se o grupo existe mas a tábua não tem linha dele, NO_WINDOW.
     */
    private FieldPlantingWindow soilWithoutWindow(Optional<SoilTexture> texture, Outcome outcome,
            boolean soilDataMissing) {
        if (texture.filter(SoilGroupClassifier::isNotZonable).isPresent()) {
            return outcome.withoutSoilOptions(PlantingWindowStatus.SOIL_NOT_ZONABLE);
        }
        if (!soilDataMissing) {
            return outcome.without(PlantingWindowStatus.NO_WINDOW);
        }
        return outcome.missingSoilData(soilDataGap(texture));
    }

    /**
     * O laudo deu só um grupo que a tábua desta cultura não usa e falta fração para calcular o outro: o tipo por argila
     * numa cultura que só tem classes AD (soja, milho, feijão e trigo em 2026/2027), com o laudo sem areia ou silte. É
     * falta de dado do laudo, não falta de janela; dizer NO_WINDOW afirmaria que o ZARC não indica plantio ali. Solo
     * informado pelo técnico não tem textura e continua NO_WINDOW.
     */
    private static boolean lacksFractionsForTable(Optional<SoilTexture> texture, Set<SoilGroup> soilGroups,
            Outcome outcome) {
        return texture.filter(t -> !t.hasAllFractions()).isPresent()
                && soilGroups.stream().noneMatch(outcome.soilOptions()::contains);
    }

    /**
     * O que falta do laudo. Laudo com argila mas sem silte ou areia não se resolve enviando o laudo de novo, e a tela
     * precisa dizer isso; frações completas que não fecham 100% não são nenhum dos dois casos e ficam sem motivo.
     */
    private static FieldPlantingWindow.SoilDataGap soilDataGap(Optional<SoilTexture> texture) {
        if (texture.isEmpty()) {
            return FieldPlantingWindow.SoilDataGap.NO_LAB_TEXTURE;
        }
        return texture.get().hasAllFractions() ? null : FieldPlantingWindow.SoilDataGap.MISSING_FRACTIONS;
    }

    private Optional<ZarcMunicipality> findMunicipality(Farm farm) {
        if (farm.getCity() == null || farm.getCity().isBlank() || farm.getState() == null) {
            return Optional.empty();
        }
        return queryPort.findMunicipality(ZarcCrop.normalize(farm.getCity()), farm.getState().trim().toUpperCase());
    }

    /**
     * Uma entrada por cultura, com o grupo de solo que a tábua dela usa e um item por ciclo. Onde a tábua tem nível
     * de manejo, vale um só: o pedido, ou o menor existente (marcado como assumido); nível pedido que a cultura não
     * tem a deixa de fora. Cultura sem nível ignora o pedido.
     */
    private static List<CropWindows> buildCropWindows(List<ZarcCrop> crops, Collection<PlantingWindow> windows,
            Set<SoilGroup> soilGroups, Integer requestedLevel) {
        List<CropWindows> result = new ArrayList<>();
        for (ZarcCrop crop : crops) {
            Map<SoilGroup, List<PlantingWindow>> bySoil = windows.stream()
                    .filter(window -> window.crop() == crop && soilGroups.contains(window.soilGroup()))
                    .collect(Collectors.groupingBy(PlantingWindow::soilGroup, LinkedHashMap::new,
                            Collectors.toList()));
            bySoil.entrySet().stream().findFirst().ifPresent(entry -> {
                List<PlantingWindow> rows = entry.getValue();
                List<Integer> levels = rows.stream().map(PlantingWindow::managementLevel).filter(Objects::nonNull)
                        .distinct().sorted().toList();
                if (!levels.isEmpty() && requestedLevel != null && !levels.contains(requestedLevel)) {
                    return;
                }
                boolean assumed = !levels.isEmpty() && requestedLevel == null;
                Integer applied = levels.isEmpty() ? null : assumed ? levels.get(0) : requestedLevel;
                List<CycleWindow> cycles = rows.stream()
                        .filter(row -> Objects.equals(row.managementLevel(), applied))
                        .sorted(Comparator.comparingInt(PlantingWindow::cycleCode))
                        .map(row -> new CycleWindow(row.cycleCode(), CultivarCycle.label(row.cycleCode()),
                                row.risks()))
                        .toList();
                result.add(new CropWindows(crop, rows.get(0).safra(), rows.get(0).ordinance(), entry.getKey(),
                        applied, levels, assumed, cycles));
            });
        }
        return result;
    }

    private static List<PlantingManagement> distinctManagements(Collection<PlantingWindow> windows) {
        return windows.stream().map(PlantingWindow::management).distinct()
                .sorted(Comparator.comparingInt(PlantingManagement::code)).toList();
    }

    private static List<SoilGroup> distinctSoilGroups(Collection<PlantingWindow> windows) {
        return windows.stream().map(PlantingWindow::soilGroup).distinct()
                .sorted(Comparator.comparingInt(SoilGroup::code)).toList();
    }
}
