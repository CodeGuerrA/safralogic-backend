package com.safralogic.backend.modules.zarc.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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
import com.safralogic.backend.modules.zarc.domain.model.SoilTexture;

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
        when(soilReports.listLayers(1L, "user-a")).thenReturn(List.of(layer(0, 40, "36", "38", "26")));

        Optional<SoilTexture> texture = resolver.resolve(7L, "user-a");

        assertEquals(0, new BigDecimal("36.00").compareTo(texture.orElseThrow().clay()));
        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(soilReports).listByCycle(anyLong(), captor.capture(), eq("user-a"));
        assertTrue(captor.getValue().getSort().getOrderFor("createdAt").isDescending());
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
}
