package com.safralogic.backend.modules.zarc.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.cycle.application.facade.FieldActiveCycleReader;
import com.safralogic.backend.modules.farm.application.facade.FarmReader;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.application.facade.FieldReader;
import com.safralogic.backend.modules.field.domain.dto.FieldSummary;
import com.safralogic.backend.modules.field.domain.enums.FieldErrorCode;
import com.safralogic.backend.modules.zarc.domain.enums.PlantingWindowStatus;
import com.safralogic.backend.modules.zarc.domain.model.FieldPlantingWindow;
import com.safralogic.backend.modules.zarc.domain.model.FieldPlantingWindow.SoilSource;
import com.safralogic.backend.modules.zarc.domain.model.PlantingManagement;
import com.safralogic.backend.modules.zarc.domain.model.PlantingWindow;
import com.safralogic.backend.modules.zarc.domain.model.RiskLevel;
import com.safralogic.backend.modules.zarc.domain.model.SoilGroup;
import com.safralogic.backend.modules.zarc.domain.model.SoilTexture;
import com.safralogic.backend.modules.zarc.domain.model.ZarcCrop;
import com.safralogic.backend.modules.zarc.domain.model.ZarcFieldProfile;
import com.safralogic.backend.modules.zarc.domain.model.ZarcMunicipality;
import com.safralogic.backend.modules.zarc.domain.port.ZarcCyclePlanReader;
import com.safralogic.backend.modules.zarc.domain.port.ZarcFieldProfileReader;
import com.safralogic.backend.modules.zarc.domain.port.ZarcWindowQueryPort;

@ExtendWith(MockitoExtension.class)
class GetFieldPlantingWindowServiceTest {

    private static final ZarcMunicipality UBERLANDIA = new ZarcMunicipality(3170206L, "Uberlândia", "MG");

    @Mock
    private FieldReader fieldFacade;
    @Mock
    private FarmReader farmFacade;
    @Mock
    private FieldSoilTextureResolver soilTextureResolver;
    @Mock
    private ZarcWindowQueryPort queryPort;
    @Mock
    private ZarcFieldProfileReader profilePort;
    @Mock
    private FieldActiveCycleReader activeCycleReader;
    @Mock
    private ZarcCyclePlanReader planPort;

    private FieldZarcContextResolver contextResolver;
    private GetFieldPlantingWindowService service;

    @BeforeEach
    void buildService() {
        contextResolver = new FieldZarcContextResolver(fieldFacade, profilePort, activeCycleReader, planPort);
        service = new GetFieldPlantingWindowService(farmFacade, soilTextureResolver, queryPort);
    }

    private FieldPlantingWindow run(Long fieldId, String userId, SoilGroup informedSoil) {
        return run(fieldId, userId, informedSoil, null, null);
    }

    private FieldPlantingWindow run(Long fieldId, String userId, SoilGroup informedSoil, PlantingManagement management,
            Integer managementLevel) {
        return service.execute(contextResolver.resolve(fieldId, userId), userId, informedSoil, management,
                managementLevel);
    }

    private static FieldSummary field(String crop) {
        return new FieldSummary(7L, 3L, crop);
    }

    private static Farm farm(String city, String state) {
        return Farm.builder().id(3L).city(city).state(state).build();
    }

    private static PlantingWindow window(ZarcCrop crop, SoilGroup soil, int cycle, int firstIndicated) {
        List<RiskLevel> risks = new ArrayList<>();
        for (int i = 1; i <= 36; i++) {
            risks.add(i >= firstIndicated && i < firstIndicated + 6 ? RiskLevel.RISK_20 : RiskLevel.NONE);
        }
        return new PlantingWindow("2026/2027", crop, 3170206L, soil, cycle, "Port.398_de_11-11-2026", risks);
    }

    private void givenReadyTable(String crop) {
        when(fieldFacade.findFieldById(7L, "user-a")).thenReturn(field(crop));
        when(queryPort.hasData()).thenReturn(true);
    }

    private void givenMunicipality() {
        when(farmFacade.findFarmById(3L, "user-a")).thenReturn(farm("Uberlândia", "MG"));
        when(queryPort.findMunicipality("uberlandia", "MG")).thenReturn(Optional.of(UBERLANDIA));
    }

    @Test
    @DisplayName("Talhão de outra conta: o 404 da facade sobe e nada é consultado")
    void execute_otherOwner_propagaNotFound() {
        when(fieldFacade.findFieldById(7L, "user-b")).thenThrow(
                new FieldNotFoundException(FieldErrorCode.FIELD_NOT_FOUND, "Talhão não encontrado", 7L));

        assertThrows(FieldNotFoundException.class, () -> run(7L, "user-b", null));
        verifyNoInteractions(queryPort, farmFacade);
    }

    @Test
    @DisplayName("Tábua ainda não carregada: SOURCE_NOT_LOADED, sem inventar janela")
    void execute_emptyTable_informaSourceNotLoaded() {
        when(fieldFacade.findFieldById(7L, "user-a")).thenReturn(field("Soja"));
        when(queryPort.hasData()).thenReturn(false);

        assertEquals(PlantingWindowStatus.SOURCE_NOT_LOADED, run(7L, "user-a", null).status());
    }

    @Test
    @DisplayName("Talhão sem cultura: CROP_NOT_SET")
    void execute_semCrop_informaCropNotSet() {
        givenReadyTable("  ");

        assertEquals(PlantingWindowStatus.CROP_NOT_SET, run(7L, "user-a", null).status());
    }

    @Test
    @DisplayName("Cultura sem zoneamento no sistema: CROP_NOT_ZONED")
    void execute_unknownCrop_informaCropNotZoned() {
        givenReadyTable("Mandioca");

        FieldPlantingWindow result = run(7L, "user-a", null);

        assertEquals(PlantingWindowStatus.CROP_NOT_ZONED, result.status());
        assertEquals("Mandioca", result.cropText());
    }

    @Test
    @DisplayName("Cidade fora da tábua: MUNICIPALITY_NOT_FOUND")
    void execute_unknownCity_informaMunicipalityNotFound() {
        givenReadyTable("Soja");
        when(farmFacade.findFarmById(3L, "user-a")).thenReturn(farm("Cidade Inventada", "MG"));
        when(queryPort.findMunicipality("cidade inventada", "MG")).thenReturn(Optional.empty());

        assertEquals(PlantingWindowStatus.MUNICIPALITY_NOT_FOUND, run(7L, "user-a", null).status());
    }

    @Test
    @DisplayName("Sem laudo com granulometria: SOIL_DATA_MISSING com as opções de solo da tábua")
    void execute_semSoilReport_informaSoilDataMissing() {
        givenReadyTable("Soja");
        givenMunicipality();
        when(queryPort.findLatestWindows(3170206L, List.of(ZarcCrop.SOYBEAN))).thenReturn(
                List.of(window(ZarcCrop.SOYBEAN, SoilGroup.AD3, 20, 20), window(ZarcCrop.SOYBEAN, SoilGroup.AD5, 20, 20)));
        when(soilTextureResolver.resolve(7L, "user-a")).thenReturn(Optional.empty());

        FieldPlantingWindow result = run(7L, "user-a", null);

        assertEquals(PlantingWindowStatus.SOIL_DATA_MISSING, result.status());
        assertEquals(List.of(SoilGroup.AD3, SoilGroup.AD5), result.soilOptions());
        assertEquals(FieldPlantingWindow.SoilDataGap.NO_LAB_TEXTURE, result.soilDataGap());
    }

    @Test
    @DisplayName("Laudo 36/38/26 dá AD5 e a janela de soja desse solo, um item por ciclo")
    void execute_comLabReport_usaAdClassDoReport() {
        givenReadyTable("Soja");
        givenMunicipality();
        when(queryPort.findLatestWindows(3170206L, List.of(ZarcCrop.SOYBEAN))).thenReturn(List.of(
                window(ZarcCrop.SOYBEAN, SoilGroup.AD3, 20, 20),
                window(ZarcCrop.SOYBEAN, SoilGroup.AD5, 21, 22),
                window(ZarcCrop.SOYBEAN, SoilGroup.AD5, 20, 21)));
        when(soilTextureResolver.resolve(7L, "user-a")).thenReturn(Optional.of(
                new SoilTexture(new BigDecimal("36"), new BigDecimal("38"), new BigDecimal("26"))));

        FieldPlantingWindow result = run(7L, "user-a", null);

        assertEquals(PlantingWindowStatus.AVAILABLE, result.status());
        assertEquals(SoilSource.LAB_REPORT, result.soilSource());
        assertEquals(UBERLANDIA, result.municipality());
        assertEquals(1, result.crops().size());
        assertEquals(SoilGroup.AD5, result.crops().get(0).soilGroup());
        assertEquals("Port.398_de_11-11-2026", result.crops().get(0).ordinance());
        assertEquals("2026/2027", result.crops().get(0).safra());
        assertEquals(List.of(20, 21), result.crops().get(0).cycles().stream().map(c -> c.cycleCode()).toList());
        assertEquals("Grupo I", result.crops().get(0).cycles().get(0).cycleLabel());
    }

    @Test
    @DisplayName("Grupo do laudo: a janela diz de qual laudo veio a água disponível e de qual a argila dos tipos")
    void execute_comLabReport_trazOLaudoDeCadaDado() {
        givenReadyTable("Soja");
        givenMunicipality();
        when(queryPort.findLatestWindows(3170206L, List.of(ZarcCrop.SOYBEAN))).thenReturn(
                List.of(window(ZarcCrop.SOYBEAN, SoilGroup.AD5, 20, 21)));
        FieldPlantingWindow.ReportSource granulometry = new FieldPlantingWindow.ReportSource(1L,
                "granulometria-2023.pdf", LocalDate.of(2023, 3, 1));
        FieldPlantingWindow.ReportSource chemistry = new FieldPlantingWindow.ReportSource(2L, "quimica-2026.pdf", null);
        when(soilTextureResolver.resolve(7L, "user-a")).thenReturn(Optional.of(new SoilTexture(
                new BigDecimal("36"), new BigDecimal("38"), new BigDecimal("26"), new BigDecimal("30"), granulometry,
                chemistry)));

        FieldPlantingWindow result = run(7L, "user-a", null);

        assertEquals(SoilSource.LAB_REPORT, result.soilSource());
        assertEquals(granulometry, result.availableWaterSource());
        assertEquals(chemistry, result.claySource());
    }

    @Test
    @DisplayName("Solo informado ou salvo pelo técnico não tem laudo de origem")
    void execute_soloInformadoOuSalvo_semOrigemDeLaudo() {
        givenSoyWithAdRows();
        givenSavedSoil(SoilGroup.AD2);
        FieldPlantingWindow.ReportSource source = new FieldPlantingWindow.ReportSource(2L, "quimica.pdf", null);
        when(soilTextureResolver.resolve(7L, "user-a")).thenReturn(Optional.of(new SoilTexture(
                new BigDecimal("52"), null, null, new BigDecimal("52"), null, source)));

        FieldPlantingWindow saved = run(7L, "user-a", null);
        FieldPlantingWindow informed = run(7L, "user-a", SoilGroup.AD3);

        assertEquals(SoilSource.SAVED, saved.soilSource());
        assertNull(saved.availableWaterSource());
        assertNull(saved.claySource());
        assertEquals(SoilSource.INFORMED, informed.soilSource());
        assertNull(informed.availableWaterSource());
        assertNull(informed.claySource());
    }

    @Test
    @DisplayName("Algodão usa o tipo de solo por argila, mesmo com as três frações no laudo")
    void execute_cotton_usaClayType() {
        givenReadyTable("Algodão");
        givenMunicipality();
        when(queryPort.findLatestWindows(3170206L, List.of(ZarcCrop.COTTON))).thenReturn(List.of(
                window(ZarcCrop.COTTON, SoilGroup.TYPE_2, 21, 20), window(ZarcCrop.COTTON, SoilGroup.TYPE_3, 21, 22)));
        when(soilTextureResolver.resolve(7L, "user-a")).thenReturn(Optional.of(
                new SoilTexture(new BigDecimal("36"), new BigDecimal("38"), new BigDecimal("26"))));

        FieldPlantingWindow result = run(7L, "user-a", null);

        assertEquals(SoilGroup.TYPE_3, result.crops().get(0).soilGroup());
    }

    @Test
    @DisplayName("Solo informado pelo técnico vale no lugar do laudo e não consulta laudo")
    void execute_informedSoil_prevaleSobreOReport() {
        givenReadyTable("Soja");
        givenMunicipality();
        when(queryPort.findLatestWindows(3170206L, List.of(ZarcCrop.SOYBEAN))).thenReturn(List.of(
                window(ZarcCrop.SOYBEAN, SoilGroup.AD3, 20, 20), window(ZarcCrop.SOYBEAN, SoilGroup.AD5, 20, 22)));

        FieldPlantingWindow result = run(7L, "user-a", SoilGroup.AD3);

        assertEquals(SoilSource.INFORMED, result.soilSource());
        assertEquals(SoilGroup.AD3, result.crops().get(0).soilGroup());
        verifyNoInteractions(soilTextureResolver);
    }

    @Test
    @DisplayName("Milho sem safra dita devolve as duas variantes quando a tábua tem as duas")
    void execute_cornSemSeason_retornaAsDuasVariants() {
        givenReadyTable("Milho");
        givenMunicipality();
        when(queryPort.findLatestWindows(any(Long.class), anyCollection())).thenReturn(List.of(
                window(ZarcCrop.CORN_FIRST_CROP, SoilGroup.AD3, 20, 20),
                window(ZarcCrop.CORN_SECOND_CROP, SoilGroup.AD3, 20, 8)));

        FieldPlantingWindow result = run(7L, "user-a", SoilGroup.AD3);

        assertEquals(List.of(ZarcCrop.CORN_FIRST_CROP, ZarcCrop.CORN_SECOND_CROP),
                result.crops().stream().map(c -> c.crop()).toList());
    }

    @Test
    @DisplayName("Município e cultura sem linha na tábua: NO_WINDOW")
    void execute_semRows_informaNoWindow() {
        givenReadyTable("Soja");
        givenMunicipality();
        when(queryPort.findLatestWindows(3170206L, List.of(ZarcCrop.SOYBEAN))).thenReturn(List.of());

        assertEquals(PlantingWindowStatus.NO_WINDOW, run(7L, "user-a", null).status());
    }

    @Test
    @DisplayName("Laudo arenoso (argila abaixo de 10%): SOIL_NOT_ZONABLE, sem oferecer escolha de grupo")
    void execute_sandySoil_informaSoilNotZonable() {
        givenReadyTable("Soja");
        givenMunicipality();
        when(queryPort.findLatestWindows(3170206L, List.of(ZarcCrop.SOYBEAN))).thenReturn(
                List.of(window(ZarcCrop.SOYBEAN, SoilGroup.AD3, 20, 20), window(ZarcCrop.SOYBEAN, SoilGroup.AD5, 20, 20)));
        when(soilTextureResolver.resolve(7L, "user-a")).thenReturn(Optional.of(
                new SoilTexture(new BigDecimal("5"), new BigDecimal("3"), new BigDecimal("92"))));

        FieldPlantingWindow result = run(7L, "user-a", null);

        assertEquals(PlantingWindowStatus.SOIL_NOT_ZONABLE, result.status());
        assertEquals(UBERLANDIA, result.municipality());
        assertEquals(List.of(), result.soilOptions());
        assertEquals(List.of(), result.crops());
    }

    @Test
    @DisplayName("Laudo só com argila abaixo de 10%: também SOIL_NOT_ZONABLE, não falta de dado")
    void execute_apenasClayAbaixoDe10_informaSoilNotZonable() {
        givenReadyTable("Soja");
        givenMunicipality();
        when(queryPort.findLatestWindows(3170206L, List.of(ZarcCrop.SOYBEAN))).thenReturn(
                List.of(window(ZarcCrop.SOYBEAN, SoilGroup.AD3, 20, 20)));
        when(soilTextureResolver.resolve(7L, "user-a")).thenReturn(Optional.of(
                new SoilTexture(new BigDecimal("8"), null, null)));

        assertEquals(PlantingWindowStatus.SOIL_NOT_ZONABLE, run(7L, "user-a", null).status());
    }

    @Test
    @DisplayName("Algodão em solo de 8% de argila: a cultura por tipo não tem janela, SOIL_NOT_ZONABLE e não NO_WINDOW")
    void execute_typeCropEmSandySoil_informaSoilNotZonable() {
        givenReadyTable("Algodão");
        givenMunicipality();
        when(queryPort.findLatestWindows(3170206L, List.of(ZarcCrop.COTTON))).thenReturn(List.of(
                window(ZarcCrop.COTTON, SoilGroup.TYPE_1, 21, 20), window(ZarcCrop.COTTON, SoilGroup.TYPE_2, 21, 22)));
        when(soilTextureResolver.resolve(7L, "user-a")).thenReturn(Optional.of(
                new SoilTexture(new BigDecimal("8"), new BigDecimal("40"), new BigDecimal("52"))));

        assertEquals(PlantingWindowStatus.SOIL_NOT_ZONABLE, run(7L, "user-a", null).status());
    }

    @Test
    @DisplayName("Laudo só com argila (52%) e soja só com classes AD: falta areia e silte, SOIL_DATA_MISSING e não NO_WINDOW")
    void execute_apenasClayComTableAd_informaSoilDataMissing() {
        givenReadyTable("Soja");
        givenMunicipality();
        when(queryPort.findLatestWindows(3170206L, List.of(ZarcCrop.SOYBEAN))).thenReturn(
                List.of(window(ZarcCrop.SOYBEAN, SoilGroup.AD3, 20, 20), window(ZarcCrop.SOYBEAN, SoilGroup.AD5, 20, 20)));
        when(soilTextureResolver.resolve(7L, "user-a")).thenReturn(Optional.of(
                new SoilTexture(new BigDecimal("52"), null, null)));

        FieldPlantingWindow result = run(7L, "user-a", null);

        assertEquals(PlantingWindowStatus.SOIL_DATA_MISSING, result.status());
        assertEquals(List.of(SoilGroup.AD3, SoilGroup.AD5), result.soilOptions());
        // O laudo existe e tem argila: a tela não pode pedir o laudo de novo, e sim dizer que faltam silte e areia.
        assertEquals(FieldPlantingWindow.SoilDataGap.MISSING_FRACTIONS, result.soilDataGap());
    }

    @Test
    @DisplayName("Laudo completo cuja classe AD não tem linha na tábua: aí sim NO_WINDOW")
    void execute_completeTextureSemRowDoGrupo_informaNoWindow() {
        givenReadyTable("Soja");
        givenMunicipality();
        when(queryPort.findLatestWindows(3170206L, List.of(ZarcCrop.SOYBEAN))).thenReturn(
                List.of(window(ZarcCrop.SOYBEAN, SoilGroup.AD3, 20, 20)));
        when(soilTextureResolver.resolve(7L, "user-a")).thenReturn(Optional.of(
                new SoilTexture(new BigDecimal("36"), new BigDecimal("38"), new BigDecimal("26"))));

        assertEquals(PlantingWindowStatus.NO_WINDOW, run(7L, "user-a", null).status());
    }

    @Test
    @DisplayName("Solo informado pelo técnico nunca vira SOIL_NOT_ZONABLE: sem linha para o grupo é NO_WINDOW")
    void execute_informedSoilSemRows_informaNoWindow() {
        givenReadyTable("Soja");
        givenMunicipality();
        when(queryPort.findLatestWindows(3170206L, List.of(ZarcCrop.SOYBEAN))).thenReturn(
                List.of(window(ZarcCrop.SOYBEAN, SoilGroup.AD3, 20, 20)));

        assertEquals(PlantingWindowStatus.NO_WINDOW, run(7L, "user-a", SoilGroup.AD1).status());
    }

    // ---- grupo de solo salvo no talhão ----

    private void givenSoyWithAdRows() {
        givenReadyTable("Soja");
        givenMunicipality();
        when(queryPort.findLatestWindows(3170206L, List.of(ZarcCrop.SOYBEAN))).thenReturn(List.of(
                window(ZarcCrop.SOYBEAN, SoilGroup.AD2, 20, 18), window(ZarcCrop.SOYBEAN, SoilGroup.AD3, 20, 20),
                window(ZarcCrop.SOYBEAN, SoilGroup.AD5, 20, 22)));
    }

    private void givenSavedSoil(SoilGroup soil) {
        when(profilePort.findByFieldId(7L)).thenReturn(
                Optional.of(new ZarcFieldProfile(PlantingManagement.SEQUEIRO, null, soil)));
    }

    @Test
    @DisplayName("Laudo só com argila e solo salvo AD2: a janela sai do solo salvo (SAVED)")
    void execute_apenasClayComSavedSoil_usaOSoloSalvo() {
        givenSoyWithAdRows();
        givenSavedSoil(SoilGroup.AD2);
        when(soilTextureResolver.resolve(7L, "user-a")).thenReturn(Optional.of(
                new SoilTexture(new BigDecimal("52"), null, null)));

        FieldPlantingWindow result = run(7L, "user-a", null);

        assertEquals(PlantingWindowStatus.AVAILABLE, result.status());
        assertEquals(SoilSource.SAVED, result.soilSource());
        assertEquals(SoilGroup.AD2, result.crops().get(0).soilGroup());
    }

    @Test
    @DisplayName("Sem laudo e com solo salvo: a janela sai do solo salvo")
    void execute_semLaudoComSavedSoil_usaOSoloSalvo() {
        givenSoyWithAdRows();
        givenSavedSoil(SoilGroup.AD3);
        when(soilTextureResolver.resolve(7L, "user-a")).thenReturn(Optional.empty());

        FieldPlantingWindow result = run(7L, "user-a", null);

        assertEquals(SoilSource.SAVED, result.soilSource());
        assertEquals(SoilGroup.AD3, result.crops().get(0).soilGroup());
    }

    @Test
    @DisplayName("Laudo completo que dá janela vence o solo salvo diferente (LAB_REPORT)")
    void execute_labReportComJanelaESavedSoil_laudoVence() {
        givenSoyWithAdRows();
        givenSavedSoil(SoilGroup.AD2);
        when(soilTextureResolver.resolve(7L, "user-a")).thenReturn(Optional.of(
                new SoilTexture(new BigDecimal("36"), new BigDecimal("38"), new BigDecimal("26"))));

        FieldPlantingWindow result = run(7L, "user-a", null);

        assertEquals(SoilSource.LAB_REPORT, result.soilSource());
        assertEquals(SoilGroup.AD5, result.crops().get(0).soilGroup());
    }

    @Test
    @DisplayName("O solo da consulta vence o solo salvo (INFORMED)")
    void execute_informedSoilComSavedSoil_consultaVence() {
        givenSoyWithAdRows();
        givenSavedSoil(SoilGroup.AD2);

        FieldPlantingWindow result = run(7L, "user-a", SoilGroup.AD5);

        assertEquals(SoilSource.INFORMED, result.soilSource());
        assertEquals(SoilGroup.AD5, result.crops().get(0).soilGroup());
    }

    @Test
    @DisplayName("Laudo arenoso continua SOIL_NOT_ZONABLE mesmo com solo salvo: escolher outro grupo não é o caminho")
    void execute_sandySoilComSavedSoil_continuaSoilNotZonable() {
        givenSoyWithAdRows();
        givenSavedSoil(SoilGroup.AD2);
        when(soilTextureResolver.resolve(7L, "user-a")).thenReturn(Optional.of(
                new SoilTexture(new BigDecimal("5"), new BigDecimal("3"), new BigDecimal("92"))));

        FieldPlantingWindow result = run(7L, "user-a", null);

        assertEquals(PlantingWindowStatus.SOIL_NOT_ZONABLE, result.status());
        assertEquals(List.of(), result.crops());
    }

    @Test
    @DisplayName("Solo salvo sem linha na tábua da cultura: NO_WINDOW, com as opções da tábua")
    void execute_savedSoilSemRows_informaNoWindow() {
        givenSoyWithAdRows();
        givenSavedSoil(SoilGroup.AD1);
        when(soilTextureResolver.resolve(7L, "user-a")).thenReturn(Optional.empty());

        FieldPlantingWindow result = run(7L, "user-a", null);

        assertEquals(PlantingWindowStatus.NO_WINDOW, result.status());
        assertEquals(List.of(SoilGroup.AD2, SoilGroup.AD3, SoilGroup.AD5), result.soilOptions());
    }

    // ---- manejo e nível de manejo (NM) ----

    private static PlantingWindow managed(ZarcCrop crop, SoilGroup soil, int cycle, int firstIndicated,
            PlantingManagement management, Integer level) {
        PlantingWindow base = window(crop, soil, cycle, firstIndicated);
        return new PlantingWindow(base.safra(), crop, base.ibgeCode(), soil, cycle, base.ordinance(), base.risks(),
                management, level);
    }

    /** A soja de um município com 4 NM na mesma chave (ciclo, solo), cada um com a janela num decêndio diferente. */
    private void givenSoyWithFourLevels() {
        givenReadyTable("Soja");
        givenMunicipality();
        when(queryPort.findLatestWindows(3170206L, List.of(ZarcCrop.SOYBEAN))).thenReturn(List.of(
                managed(ZarcCrop.SOYBEAN, SoilGroup.AD3, 21, 28, PlantingManagement.SEQUEIRO, 4),
                managed(ZarcCrop.SOYBEAN, SoilGroup.AD3, 21, 10, PlantingManagement.SEQUEIRO, 2),
                managed(ZarcCrop.SOYBEAN, SoilGroup.AD3, 21, 14, PlantingManagement.SEQUEIRO, 1),
                managed(ZarcCrop.SOYBEAN, SoilGroup.AD3, 21, 20, PlantingManagement.SEQUEIRO, 3)));
    }

    private static int firstIndicated(FieldPlantingWindow.CropWindows crop) {
        return crop.cycles().get(0).risks().indexOf(RiskLevel.RISK_20) + 1;
    }

    @Test
    @DisplayName("A chave com 4 NM não se mistura: NM1 e NM4 devolvem cada um a sua janela, e só ela")
    void execute_fourLevels_naoMisturaAsWindows() {
        givenSoyWithFourLevels();

        FieldPlantingWindow nm1 = run(7L, "user-a", SoilGroup.AD3, null, 1);
        FieldPlantingWindow nm4 = run(7L, "user-a", SoilGroup.AD3, null, 4);

        assertEquals(1, nm1.crops().get(0).cycles().size());
        assertEquals(14, firstIndicated(nm1.crops().get(0)));
        assertEquals(1, nm1.crops().get(0).managementLevel());
        assertEquals(false, nm1.crops().get(0).managementLevelAssumed());
        assertEquals(1, nm4.crops().get(0).cycles().size());
        assertEquals(28, firstIndicated(nm4.crops().get(0)));
        assertEquals(4, nm4.crops().get(0).managementLevel());
        assertEquals(List.of(1, 2, 3, 4), nm4.crops().get(0).managementLevels());
    }

    @Test
    @DisplayName("Sem NM pedido onde a tábua tem nível: aplica o NM1 e marca como assumido")
    void execute_semLevelPedido_assumeNm1() {
        givenSoyWithFourLevels();

        FieldPlantingWindow result = run(7L, "user-a", SoilGroup.AD3, null, null);

        assertEquals(PlantingWindowStatus.AVAILABLE, result.status());
        assertEquals(1, result.crops().get(0).managementLevel());
        assertEquals(true, result.crops().get(0).managementLevelAssumed());
        assertEquals(14, firstIndicated(result.crops().get(0)));
        assertEquals(PlantingManagement.SEQUEIRO, result.management());
    }

    @Test
    @DisplayName("NM pedido que a cultura não tem: sem janela (NO_WINDOW), sem aplicar outro nível em silêncio")
    void execute_unavailableLevel_informaNoWindow() {
        givenReadyTable("Soja");
        givenMunicipality();
        when(queryPort.findLatestWindows(3170206L, List.of(ZarcCrop.SOYBEAN))).thenReturn(List.of(
                managed(ZarcCrop.SOYBEAN, SoilGroup.AD3, 21, 14, PlantingManagement.SEQUEIRO, 1),
                managed(ZarcCrop.SOYBEAN, SoilGroup.AD3, 21, 10, PlantingManagement.SEQUEIRO, 2)));

        assertEquals(PlantingWindowStatus.NO_WINDOW, run(7L, "user-a", SoilGroup.AD3, null, 4).status());
    }

    @Test
    @DisplayName("Chave sem NM devolve a lista de níveis vazia, nada assumido, e ignora o NM pedido")
    void execute_keySemLevel_retornaLevelsVazios() {
        givenReadyTable("Algodão");
        givenMunicipality();
        when(queryPort.findLatestWindows(3170206L, List.of(ZarcCrop.COTTON))).thenReturn(List.of(
                window(ZarcCrop.COTTON, SoilGroup.TYPE_2, 21, 20)));

        FieldPlantingWindow result = run(7L, "user-a", SoilGroup.TYPE_2, null, 3);

        assertEquals(PlantingWindowStatus.AVAILABLE, result.status());
        assertEquals(List.of(), result.crops().get(0).managementLevels());
        assertEquals(null, result.crops().get(0).managementLevel());
        assertEquals(false, result.crops().get(0).managementLevelAssumed());
    }

    @Test
    @DisplayName("Irrigado devolve a janela irrigada, e os dois manejos aparecem como opção")
    void execute_irrigated_retornaIrrigatedWindow() {
        givenReadyTable("Feijão 1ª safra");
        givenMunicipality();
        when(queryPort.findLatestWindows(3170206L, List.of(ZarcCrop.BEAN_FIRST_CROP))).thenReturn(List.of(
                managed(ZarcCrop.BEAN_FIRST_CROP, SoilGroup.AD3, 21, 10, PlantingManagement.SEQUEIRO, null),
                managed(ZarcCrop.BEAN_FIRST_CROP, SoilGroup.AD3, 21, 3, PlantingManagement.IRRIGADO, null)));

        FieldPlantingWindow irrigated = run(7L, "user-a", SoilGroup.AD3, PlantingManagement.IRRIGADO, null);
        FieldPlantingWindow rainfed = run(7L, "user-a", SoilGroup.AD3, null, null);

        assertEquals(PlantingManagement.IRRIGADO, irrigated.management());
        assertEquals(3, firstIndicated(irrigated.crops().get(0)));
        assertEquals(List.of(PlantingManagement.SEQUEIRO, PlantingManagement.IRRIGADO), irrigated.managementOptions());
        assertEquals(10, firstIndicated(rainfed.crops().get(0)));
    }

    @Test
    @DisplayName("Manejo que a cultura não tem no município: NO_WINDOW com os manejos que existem")
    void execute_managementForaDaTable_informaNoWindowComOptions() {
        givenReadyTable("Soja");
        givenMunicipality();
        when(queryPort.findLatestWindows(3170206L, List.of(ZarcCrop.SOYBEAN))).thenReturn(List.of(
                managed(ZarcCrop.SOYBEAN, SoilGroup.AD3, 21, 14, PlantingManagement.SEQUEIRO, 1)));

        FieldPlantingWindow result = run(7L, "user-a", SoilGroup.AD3, PlantingManagement.IRRIGADO, null);

        assertEquals(PlantingWindowStatus.NO_WINDOW, result.status());
        assertEquals(PlantingManagement.IRRIGADO, result.management());
        assertEquals(List.of(PlantingManagement.SEQUEIRO), result.managementOptions());
    }

    @Test
    @DisplayName("O dono do talhão é conferido antes de carregar qualquer janela, também com manejo e NM")
    void execute_otherOwnerComManagement_paraAntesDaTable() {
        when(fieldFacade.findFieldById(7L, "user-b")).thenThrow(
                new FieldNotFoundException(FieldErrorCode.FIELD_NOT_FOUND, "Talhão não encontrado", 7L));

        assertThrows(FieldNotFoundException.class,
                () -> run(7L, "user-b", null, PlantingManagement.IRRIGADO, 2));
        verifyNoInteractions(queryPort, farmFacade);
    }

    // ---- perfil do talhão ----

    @Test
    @DisplayName("Sem manejo nem NM na consulta, valem os do perfil salvo (NM2 do sequeiro, não assumido)")
    void execute_savedProfileESemPedido_usaOProfile() {
        givenSoyWithFourLevels();
        when(profilePort.findByFieldId(7L)).thenReturn(Optional.of(new ZarcFieldProfile(PlantingManagement.SEQUEIRO, 2)));

        FieldPlantingWindow result = run(7L, "user-a", SoilGroup.AD3, null, null);

        assertEquals(2, result.crops().get(0).managementLevel());
        assertEquals(false, result.crops().get(0).managementLevelAssumed());
        assertEquals(10, firstIndicated(result.crops().get(0)));
    }

    @Test
    @DisplayName("O que a consulta pede vence o perfil salvo")
    void execute_queryComManagement_prevaleSobreOSavedProfile() {
        givenSoyWithFourLevels();
        when(profilePort.findByFieldId(7L)).thenReturn(Optional.of(new ZarcFieldProfile(PlantingManagement.SEQUEIRO, 2)));

        FieldPlantingWindow result = run(7L, "user-a", SoilGroup.AD3, null, 4);

        assertEquals(4, result.crops().get(0).managementLevel());
        assertEquals(28, firstIndicated(result.crops().get(0)));
    }

    @Test
    @DisplayName("Perfil sem NM: o manejo do perfil vale e o NM continua assumido (NM1)")
    void execute_savedProfileSemLevel_assumeNm1() {
        givenSoyWithFourLevels();
        when(profilePort.findByFieldId(7L)).thenReturn(Optional.of(new ZarcFieldProfile(PlantingManagement.SEQUEIRO, null)));

        FieldPlantingWindow result = run(7L, "user-a", SoilGroup.AD3, null, null);

        assertEquals(1, result.crops().get(0).managementLevel());
        assertEquals(true, result.crops().get(0).managementLevelAssumed());
    }

    @Test
    @DisplayName("Perfil irrigado com NM3: o manejo do perfil vale; pedir sequeiro na consulta não herda o NM3 dele")
    void execute_managementDiferenteDoProfile_naoHerdaOLevel() {
        givenReadyTable("Soja");
        givenMunicipality();
        when(queryPort.findLatestWindows(3170206L, List.of(ZarcCrop.SOYBEAN))).thenReturn(List.of(
                managed(ZarcCrop.SOYBEAN, SoilGroup.AD3, 21, 10, PlantingManagement.IRRIGADO, 3),
                managed(ZarcCrop.SOYBEAN, SoilGroup.AD3, 21, 14, PlantingManagement.SEQUEIRO, 1),
                managed(ZarcCrop.SOYBEAN, SoilGroup.AD3, 21, 20, PlantingManagement.SEQUEIRO, 3)));
        when(profilePort.findByFieldId(7L)).thenReturn(Optional.of(new ZarcFieldProfile(PlantingManagement.IRRIGADO, 3)));

        FieldPlantingWindow fromProfile = run(7L, "user-a", SoilGroup.AD3, null, null);
        FieldPlantingWindow rainfedQuery = run(7L, "user-a", SoilGroup.AD3, PlantingManagement.SEQUEIRO, null);

        assertEquals(PlantingManagement.IRRIGADO, fromProfile.management());
        assertEquals(10, firstIndicated(fromProfile.crops().get(0)));
        assertEquals(PlantingManagement.SEQUEIRO, rainfedQuery.management());
        assertEquals(1, rainfedQuery.crops().get(0).managementLevel());
        assertEquals(true, rainfedQuery.crops().get(0).managementLevelAssumed());
    }
}
