package com.safralogic.backend.modules.soilanalysis.application.facade;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import com.safralogic.backend.modules.soilanalysis.application.service.ListSoilAnalysesByCycleService;
import com.safralogic.backend.modules.soilanalysis.application.service.ListSoilAnalysesService;
import com.safralogic.backend.modules.soilanalysis.application.service.ListSoilAnalysisLayersService;
import com.safralogic.backend.modules.soilanalysis.application.service.SoilAnalysisAccessGuard;
import com.safralogic.backend.modules.soilanalysis.domain.dto.SoilReportSummary;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;

@ExtendWith(MockitoExtension.class)
class SoilAnalysisQueryFacadeTest {

    private static final Pageable PAGE = PageRequest.of(0, 10);

    @Mock
    private SoilAnalysisAccessGuard guard;
    @Mock
    private ListSoilAnalysesService listService;
    @Mock
    private ListSoilAnalysesByCycleService listByCycleService;
    @Mock
    private ListSoilAnalysisLayersService listLayersService;

    private SoilAnalysisQueryFacade facade;

    @BeforeEach
    void setUp() {
        facade = new SoilAnalysisQueryFacade(guard, listService, listByCycleService, listLayersService,
                JsonMapper.builder().build());
    }

    private SoilReportSummary onlyReportOfField(String rawExtraction) {
        SoilAnalysis report = SoilAnalysis.builder().id(5L).fieldId(7L).fileName("granulometria.pdf")
                .rawExtraction(rawExtraction).createdAt(LocalDateTime.of(2026, 11, 10, 14, 30)).build();
        when(listService.execute(7L, PAGE)).thenReturn(new PageImpl<>(List.of(report)));
        return facade.listByField(7L, PAGE, "user-a").getContent().get(0);
    }

    @Test
    @DisplayName("O resumo traz o nome do arquivo, o dia do envio e o dia que o laboratório imprimiu no laudo")
    void listByField_laudoLido_trazDataDoLaudoEDoEnvio() {
        SoilReportSummary summary = onlyReportOfField("{\"labName\":\"Lab\",\"reportDate\":\"2023-03-01\"}");

        assertThat(summary.reportId()).isEqualTo(5L);
        assertThat(summary.fileName()).isEqualTo("granulometria.pdf");
        assertThat(summary.reportDate()).isEqualTo(LocalDate.of(2023, 3, 1));
        assertThat(summary.uploadedAt()).isEqualTo(LocalDate.of(2026, 11, 10));
        assertThat(summary.effectiveDate()).isEqualTo(LocalDate.of(2023, 3, 1));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = { "", "não é json", "{}", "{\"reportDate\":null}", "{\"reportDate\":\"março/2023\"}",
            "{\"reportDate\":\"2023-13-45\"}", "{\"reportDate\":\"31/02/2026\"}",
            "{\"reportDate\":\"2026/08/25\"}", "{\"reportDate\":\"25-08-2026\"}" })
    @DisplayName("Sem data legível no laudo, a data do laudo fica nula e o resumo ordena pelo dia do envio")
    void listByField_semDataLegivel_usaODiaDoEnvio(String rawExtraction) {
        SoilReportSummary summary = onlyReportOfField(rawExtraction);

        assertThat(summary.reportDate()).isNull();
        assertThat(summary.effectiveDate()).isEqualTo(LocalDate.of(2026, 11, 10));
    }

    @ParameterizedTest
    @CsvSource({ "25/08/2026, 2026-08-25", "30/08/2019, 2019-08-30", " 02/09/2019 , 2019-09-02",
            "2019-09-02, 2019-09-02" })
    @DisplayName("A data do laudo vale em AAAA-MM-DD e em DD/MM/AAAA, como os laudos brasileiros a imprimem")
    void listByField_dataEmIsoOuDiaMesAno_leOsDois(String printed, LocalDate expected) {
        SoilReportSummary summary = onlyReportOfField("{\"reportDate\":\"" + printed + "\"}");

        assertThat(summary.reportDate()).isEqualTo(expected);
        assertThat(summary.effectiveDate()).isEqualTo(expected);
    }

    @Test
    @DisplayName("Os laudos do ciclo também trazem as datas")
    void listByCycle_trazAsDatas() {
        SoilAnalysis report = SoilAnalysis.builder().id(6L).fieldId(7L).fileName("c.pdf")
                .rawExtraction("{\"reportDate\":\"2024-05-02\"}").createdAt(LocalDateTime.of(2024, 6, 1, 8, 0)).build();
        when(listByCycleService.execute(any(), any())).thenReturn(new PageImpl<>(List.of(report)));

        SoilReportSummary summary = facade.listByCycle(11L, PAGE, "user-a").getContent().get(0);

        assertThat(summary.reportDate()).isEqualTo(LocalDate.of(2024, 5, 2));
        assertThat(summary.uploadedAt()).isEqualTo(LocalDate.of(2024, 6, 1));
    }
}
