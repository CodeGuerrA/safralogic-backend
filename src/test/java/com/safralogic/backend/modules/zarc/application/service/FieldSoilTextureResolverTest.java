package com.safralogic.backend.modules.zarc.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import com.safralogic.backend.modules.cycle.application.facade.FieldCyclesLister;
import com.safralogic.backend.modules.cycle.domain.dto.CycleSummary;
import com.safralogic.backend.modules.soilanalysis.application.facade.SoilReportReader;
import com.safralogic.backend.modules.soilanalysis.domain.dto.SoilLayerSample;
import com.safralogic.backend.modules.soilanalysis.domain.dto.SoilReportSummary;
import com.safralogic.backend.modules.zarc.domain.model.SoilGroup;
import com.safralogic.backend.modules.zarc.domain.model.SoilTexture;
import com.safralogic.backend.modules.zarc.domain.service.SoilGroupClassifier;

@ExtendWith(MockitoExtension.class)
class FieldSoilTextureResolverTest {

    @Mock
    private SoilReportReader soilReports;
    @Mock
    private FieldCyclesLister cyclesLister;
    @InjectMocks
    private FieldSoilTextureResolver resolver;

    private static SoilReportSummary report(long id) {
        return new SoilReportSummary(id, 7L);
    }

    private static SoilLayerSample layer(int from, int to, String clay, String silt, String sand) {
        return new SoilLayerSample(null, from, to, new BigDecimal(clay), new BigDecimal(silt), new BigDecimal(sand));
    }

    private void givenActiveReport(SoilLayerSample... layers) {
        Page<SoilReportSummary> page = new PageImpl<>(List.of(report(1L)));
        when(soilReports.listByField(eq(7L), any(Pageable.class), eq("user-a"))).thenReturn(page);
        when(soilReports.listLayers(1L, "user-a")).thenReturn(List.of(layers));
    }

    @Test
    @DisplayName("Média ponderada pela espessura: 10 cm de argila 10 e 30 cm de argila 30 dão 25")
    void resolve_layersDeEspessurasDiferentes_calculaMediaPonderada() {
        givenActiveReport(layer(0, 10, "10", "30", "60"), layer(10, 40, "30", "30", "40"));

        SoilTexture texture = resolver.resolve(7L, "user-a").orElseThrow();

        assertEquals(0, new BigDecimal("25.00").compareTo(texture.clay()));
        assertEquals(0, new BigDecimal("30.00").compareTo(texture.silt()));
        assertEquals(0, new BigDecimal("45.00").compareTo(texture.sand()));
    }

    @Test
    @DisplayName("Corte de profundidade: frações e AD em 0 a 40 cm, argila dos tipos em 0 a 50 cm")
    void resolve_layersAcimaDe40cm_cortaFractionsEm40ETypeClayEm50() {
        // 0-20 argila 10; 20-60 argila 40. Em 0-40: pesos 20 e 20 (argila 25). Em 0-50: pesos 20 e 30 (argila 28).
        givenActiveReport(layer(0, 20, "10", "20", "70"), layer(20, 60, "40", "30", "30"));

        SoilTexture texture = resolver.resolve(7L, "user-a").orElseThrow();

        assertEquals(0, new BigDecimal("25.00").compareTo(texture.clay()));
        assertEquals(0, new BigDecimal("28.00").compareTo(texture.clayTo50cm()));
    }

    @Test
    @DisplayName("Camada toda abaixo de 40 cm não pesa nas frações, mas pesa na argila de 0 a 50 cm")
    void resolve_layerAbaixoDe40cm_contaSoNaClayDe50cm() {
        givenActiveReport(layer(0, 40, "20", "30", "50"), layer(40, 60, "40", "30", "30"));

        SoilTexture texture = resolver.resolve(7L, "user-a").orElseThrow();

        assertEquals(0, new BigDecimal("20.00").compareTo(texture.clay()));
        // 0-40 (40 cm, argila 20) e 40-50 (10 cm, argila 40): 28
        assertEquals(0, new BigDecimal("24.00").compareTo(texture.clayTo50cm()));
    }

    @Test
    @DisplayName("Os laudos da lista vêm dos mais recentes (createdAt decrescente), não de uma página sem ordem")
    void resolve_reportsRecentes_pedeOrdenadoPorCreatedAtDesc() {
        givenActiveReport(layer(0, 40, "20", "30", "50"));

        resolver.resolve(7L, "user-a");

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(soilReports).listByField(eq(7L), captor.capture(), eq("user-a"));
        Sort.Order order = captor.getValue().getSort().getOrderFor("createdAt");
        assertTrue(order != null && order.isDescending(), "ordem esperada: createdAt DESC");
    }

    @Test
    @DisplayName("Sem laudo da safra ativa, usa o da safra mais recente do talhão, também ordenado")
    void resolve_semReportNoActiveCycle_usaOCycleMaisRecente() {
        when(soilReports.listByField(eq(7L), any(Pageable.class), eq("user-a"))).thenReturn(Page.empty());
        when(cyclesLister.listCyclesByField(7L, "user-a")).thenReturn(List.of(
                new CycleSummary(10L, LocalDate.of(2024, 9, 1)),
                new CycleSummary(11L, LocalDate.of(2025, 9, 1))));
        when(soilReports.listByCycle(eq(11L), any(Pageable.class), eq("user-a")))
                .thenReturn(new PageImpl<>(List.of(report(1L))));
        when(soilReports.listByCycle(eq(10L), any(Pageable.class), eq("user-a"))).thenReturn(Page.empty());
        when(soilReports.listLayers(1L, "user-a")).thenReturn(List.of(layer(0, 40, "36", "38", "26")));

        Optional<SoilTexture> texture = resolver.resolve(7L, "user-a");

        assertEquals(0, new BigDecimal("36.00").compareTo(texture.orElseThrow().clay()));
        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(soilReports, times(2)).listByCycle(anyLong(), captor.capture(), eq("user-a"));
        captor.getAllValues().forEach(page -> assertTrue(page.getSort().getOrderFor("createdAt").isDescending()));
    }

    @Test
    @DisplayName("Sem argila em nenhum laudo, a busca para nas 5 safras mais recentes (as antigas nem são consultadas)")
    void resolve_semArgilaEmNenhumLaudo_consultaSoAs5SafrasMaisRecentes() {
        when(soilReports.listByField(eq(7L), any(Pageable.class), eq("user-a"))).thenReturn(Page.empty());
        List<CycleSummary> cycles = new java.util.ArrayList<>();
        for (int i = 1; i <= 8; i++) {
            cycles.add(new CycleSummary((long) i, LocalDate.of(2018 + i, 9, 1)));
        }
        when(cyclesLister.listCyclesByField(7L, "user-a")).thenReturn(cycles);
        when(soilReports.listByCycle(anyLong(), any(Pageable.class), eq("user-a"))).thenReturn(Page.empty());

        assertTrue(resolver.resolve(7L, "user-a").isEmpty());

        // as safras 8, 7, 6, 5 e 4 (as de início mais recente); 1, 2 e 3 ficam de fora
        for (long recent = 4; recent <= 8; recent++) {
            verify(soilReports).listByCycle(eq(recent), any(Pageable.class), eq("user-a"));
        }
        for (long old = 1; old <= 3; old++) {
            verify(soilReports, org.mockito.Mockito.never()).listByCycle(eq(old), any(Pageable.class), eq("user-a"));
        }
    }

    // ---- Granulometria e argila de laudos diferentes, ordenados pela data do laudo ----

    private static SoilReportSummary dated(long id, String fileName, String reportDate, String uploadedAt) {
        return new SoilReportSummary(id, 7L, fileName, reportDate == null ? null : LocalDate.parse(reportDate),
                LocalDate.parse(uploadedAt));
    }

    private static SoilLayerSample clayOnly(int from, int to, String clay) {
        return new SoilLayerSample(null, from, to, new BigDecimal(clay), null, null);
    }

    /** Os laudos da safra ativa, como o banco os entrega: do mais recentemente enviado ao mais antigo. */
    private void givenActiveReports(SoilReportSummary... reports) {
        when(soilReports.listByField(eq(7L), any(Pageable.class), eq("user-a")))
                .thenReturn(new PageImpl<>(List.of(reports)));
    }

    private void givenLayers(long reportId, SoilLayerSample... layers) {
        // lenient: o laudo mais antigo só é aberto se o mais novo não bastar, e cada teste diz qual é qual.
        lenient().when(soilReports.listLayers(reportId, "user-a")).thenReturn(List.of(layers));
    }

    @Test
    @DisplayName("Granulometria antiga completa e química nova só com argila: dá a classe AD, e a argila dos tipos é a nova")
    void resolve_granulometriaAntigaCompletaEQuimicaNovaSoComArgila_daClasseAD() {
        givenActiveReports(dated(2L, "quimica-2026.pdf", "2026-08-01", "2026-08-10"),
                dated(1L, "granulometria-2023.pdf", "2023-03-01", "2023-03-05"));
        givenLayers(2L, clayOnly(0, 20, "30"), clayOnly(20, 40, "30"));
        givenLayers(1L, layer(0, 40, "36", "38", "26"));

        SoilTexture texture = resolver.resolve(7L, "user-a").orElseThrow();

        assertTrue(texture.hasAllFractions(), "as três frações vêm do laudo de granulometria");
        assertEquals(0, new BigDecimal("36.00").compareTo(texture.clay()));
        assertEquals(0, new BigDecimal("38.00").compareTo(texture.silt()));
        assertEquals(0, new BigDecimal("26.00").compareTo(texture.sand()));
        assertEquals(0, new BigDecimal("30.00").compareTo(texture.clayTo50cm()), "a argila dos tipos é a mais recente");
        assertEquals(Set.of(SoilGroup.TYPE_2, SoilGroup.AD5), SoilGroupClassifier.classify(texture));
        assertEquals(1L, texture.availableWaterSource().soilAnalysisId());
        assertEquals("granulometria-2023.pdf", texture.availableWaterSource().fileName());
        assertEquals(LocalDate.of(2023, 3, 1), texture.availableWaterSource().reportDate());
        assertEquals(2L, texture.claySource().soilAnalysisId());
        assertEquals("quimica-2026.pdf", texture.claySource().fileName());
    }

    @Test
    @DisplayName("Ordena pela data do laudo, não pela do envio: o PDF antigo enviado hoje não é o mais recente")
    void resolve_laudoAntigoEnviadoHoje_perdeParaOLaudoMaisNovoDoLaboratorio() {
        givenActiveReports(dated(1L, "antigo-enviado-hoje.pdf", "2019-05-01", "2026-11-10"),
                dated(2L, "novo.pdf", "2025-06-01", "2024-01-01"));
        givenLayers(1L, layer(0, 40, "20", "30", "50"));
        givenLayers(2L, layer(0, 40, "40", "30", "30"));

        SoilTexture texture = resolver.resolve(7L, "user-a").orElseThrow();

        assertEquals(0, new BigDecimal("40.00").compareTo(texture.clayTo50cm()));
        assertEquals(2L, texture.claySource().soilAnalysisId());
        assertEquals(2L, texture.availableWaterSource().soilAnalysisId());
        verify(soilReports, never()).listLayers(eq(1L), any());
    }

    @Test
    @DisplayName("Laudo sem data impressa se ordena pelo dia do envio, e a fonte não inventa data de laudo")
    void resolve_laudoSemDataDoLaudo_usaODiaDoEnvio() {
        givenActiveReports(dated(1L, "a.pdf", null, "2024-01-01"), dated(2L, "b.pdf", null, "2025-01-01"));
        givenLayers(1L, layer(0, 40, "20", "30", "50"));
        givenLayers(2L, layer(0, 40, "40", "30", "30"));

        SoilTexture texture = resolver.resolve(7L, "user-a").orElseThrow();

        assertEquals(2L, texture.claySource().soilAnalysisId());
        assertEquals(null, texture.claySource().reportDate());
        verify(soilReports, never()).listLayers(eq(1L), any());
    }

    @Test
    @DisplayName("Nunca mistura frações de laudos diferentes: areia de um e silte de outro não fazem classe AD")
    void resolve_fracoesEmLaudosDiferentes_naoMisturaNemDaAD() {
        givenActiveReports(dated(2L, "novo.pdf", "2026-08-01", "2026-08-02"),
                dated(1L, "antigo.pdf", "2023-03-01", "2023-03-02"));
        givenLayers(2L, new SoilLayerSample(null, 0, 40, new BigDecimal("30"), null, new BigDecimal("20")));
        givenLayers(1L, new SoilLayerSample(null, 0, 40, new BigDecimal("30"), new BigDecimal("40"), null));

        SoilTexture texture = resolver.resolve(7L, "user-a").orElseThrow();

        assertFalse(texture.hasAllFractions());
        assertEquals(null, texture.availableWaterSource());
        assertEquals(2L, texture.claySource().soilAnalysisId());
    }

    @ParameterizedTest(name = "areia {0}: soma {1}, serve para AD = {2}")
    @CsvSource({ "22,96,false", "23,97,true", "29,103,true", "30,104,false" })
    @DisplayName("Amostra cuja soma areia + silte + argila foge de 100% em mais de 3 pontos não serve para AD")
    void resolve_somaDasFracoes_toleraTresPontos(String sand, int sum, boolean serves) {
        givenActiveReports(dated(1L, "a.pdf", "2026-01-01", "2026-01-02"));
        givenLayers(1L, layer(0, 40, "36", "38", sand));

        SoilTexture texture = resolver.resolve(7L, "user-a").orElseThrow();

        assertEquals(serves, texture.hasAllFractions(), "soma " + sum);
        assertEquals(serves, texture.availableWaterSource() != null);
        // a argila dos tipos não depende da soma
        assertEquals(0, new BigDecimal("36.00").compareTo(texture.clayTo50cm()));
    }

    @Test
    @DisplayName("Laudo mais novo com soma errada cede a AD ao mais antigo que fecha, e a argila continua a do novo")
    void resolve_laudoNovoComSomaErrada_usaOAntigoQueFecha() {
        givenActiveReports(dated(2L, "novo.pdf", "2026-08-01", "2026-08-02"),
                dated(1L, "antigo.pdf", "2023-03-01", "2023-03-02"));
        givenLayers(2L, layer(0, 40, "36", "38", "20"));
        givenLayers(1L, layer(0, 40, "36", "38", "26"));

        SoilTexture texture = resolver.resolve(7L, "user-a").orElseThrow();

        assertEquals(1L, texture.availableWaterSource().soilAnalysisId());
        assertEquals(2L, texture.claySource().soilAnalysisId());
    }

    @Test
    @DisplayName("Laudo cuja camada de 0 a 40 cm não tem as três frações inteiras não serve para AD (não completa com outra camada)")
    void resolve_camadaIncompletaNoLaudo_naoServePraAD() {
        givenActiveReports(dated(2L, "novo.pdf", "2026-08-01", "2026-08-02"),
                dated(1L, "antigo.pdf", "2023-03-01", "2023-03-02"));
        givenLayers(2L, layer(0, 20, "36", "38", "26"), clayOnly(20, 40, "36"));
        givenLayers(1L, layer(0, 40, "30", "40", "30"));

        SoilTexture texture = resolver.resolve(7L, "user-a").orElseThrow();

        assertEquals(1L, texture.availableWaterSource().soilAnalysisId());
    }

    @Test
    @DisplayName("Para de abrir laudos quando já achou as frações e a argila: o mais antigo nem é consultado")
    void resolve_achouTudoNoMaisRecente_naoAbreOsOutros() {
        givenActiveReports(dated(2L, "novo.pdf", "2026-08-01", "2026-08-02"),
                dated(1L, "antigo.pdf", "2023-03-01", "2023-03-02"));
        givenLayers(2L, layer(0, 40, "36", "38", "26"));

        resolver.resolve(7L, "user-a");

        verify(soilReports, never()).listLayers(eq(1L), any());
    }

    @Test
    @DisplayName("O mesmo laudo na safra ativa e na lista da safra entra uma vez só")
    void resolve_laudoRepetidoEntreAsListas_abreUmaVez() {
        givenActiveReports(dated(1L, "a.pdf", "2023-03-01", "2023-03-02"));
        when(cyclesLister.listCyclesByField(7L, "user-a"))
                .thenReturn(List.of(new CycleSummary(11L, LocalDate.of(2025, 9, 1))));
        when(soilReports.listByCycle(eq(11L), any(Pageable.class), eq("user-a")))
                .thenReturn(new PageImpl<>(List.of(dated(1L, "a.pdf", "2023-03-01", "2023-03-02"))));
        givenLayers(1L, clayOnly(0, 40, "30"));

        resolver.resolve(7L, "user-a");

        verify(soilReports, times(1)).listLayers(eq(1L), any());
    }

    @Test
    @DisplayName("A busca tem teto: no máximo 10 laudos por lista, dos enviados mais recentemente")
    void resolve_listaDeLaudos_temTetoDe10PorLista() {
        givenActiveReports(dated(1L, "a.pdf", "2023-03-01", "2023-03-02"));
        givenLayers(1L, layer(0, 40, "36", "38", "26"));

        resolver.resolve(7L, "user-a");

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(soilReports).listByField(eq(7L), captor.capture(), eq("user-a"));
        assertEquals(10, captor.getValue().getPageSize());
    }
}
