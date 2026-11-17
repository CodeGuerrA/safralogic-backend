package com.safralogic.backend.modules.zarc.infrastructure.external;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.zarc.domain.model.MunicipalityWindow;
import com.safralogic.backend.modules.zarc.domain.model.PlantingManagement;
import com.safralogic.backend.modules.zarc.domain.model.RiskLevel;
import com.safralogic.backend.modules.zarc.domain.model.SoilGroup;
import com.safralogic.backend.modules.zarc.domain.model.ZarcCrop;
import com.safralogic.backend.modules.zarc.domain.port.ReadStats;

class MapaZarcCsvReaderTest {

    private static final String HEADER = "﻿Nome_cultura;SafraIni;SafraFin;Cod_Cultura;Cod_Ciclo;Cod_Solo;geocodigo;UF;municipio;"
            + "Cod_Clima;Nome_Clima;Cod_Outros_Manejos;Nome_Outros_Manejos;Produtividade;Cod_NM;Cod_Munic;Cod_Meso;"
            + "Cod_Micro;Portaria;" + decendioColumns();

    private static String decendioColumns() {
        List<String> names = new ArrayList<>();
        for (int i = 1; i <= 36; i++) {
            names.add("dec" + i);
        }
        return String.join(";", names);
    }

    /** Linha da tábua: 6 decêndios com o risco dado a partir do decêndio {@code from}. */
    private static String row(String cropCode, String safraStart, String safraEnd, int cycle, int soil, int management,
            int climate, int from, int risk) {
        List<String> decendios = new ArrayList<>();
        for (int i = 1; i <= 36; i++) {
            decendios.add(i >= from && i < from + 6 ? String.valueOf(risk) : "0");
        }
        return String.join(";", "Cultura", safraStart, safraEnd, cropCode, String.valueOf(cycle), String.valueOf(soil),
                "3170206", "MG", "Uberlândia", String.valueOf(climate), "Não se aplica", String.valueOf(management),
                "Sequeiro", "", "", "009025", "10", "050", "Port.398_de_11-11-2026", String.join(";", decendios));
    }

    private static List<MunicipalityWindow> read(String safra, String... lines) throws IOException {
        String csv = HEADER + "\n" + String.join("\n", lines) + "\n";
        List<MunicipalityWindow> rows = new ArrayList<>();
        try (var reader = new MapaZarcSourceAdapter.CsvReader(
                new ByteArrayInputStream(csv.getBytes(StandardCharsets.UTF_8)), safra)) {
            reader.rows().forEachRemaining(rows::add);
        }
        return rows;
    }

    @Test
    @DisplayName("Lê município, solo, ciclo, portaria e os 36 decêndios, ignorando o BOM do cabeçalho")
    void rows_headerComBom_leARowCompleta() throws IOException {
        List<MunicipalityWindow> rows = read("2026/2027",
                row("12016720000011", "2026", "2027", 21, 13, 1, 0, 11, 20));

        assertEquals(1, rows.size());
        MunicipalityWindow found = rows.get(0);
        assertEquals(3170206L, found.municipality().ibgeCode());
        assertEquals("Uberlândia", found.municipality().name());
        assertEquals("MG", found.municipality().uf());
        assertEquals(ZarcCrop.SOYBEAN, found.window().crop());
        assertEquals(SoilGroup.AD3, found.window().soilGroup());
        assertEquals(21, found.window().cycleCode());
        assertEquals("Port.398_de_11-11-2026", found.window().ordinance());
        assertEquals(RiskLevel.NONE, found.window().riskAt(10));
        assertEquals(RiskLevel.RISK_20, found.window().riskAt(11));
        assertEquals(RiskLevel.RISK_20, found.window().riskAt(16));
        assertEquals(RiskLevel.NONE, found.window().riskAt(17));
    }

    @Test
    @DisplayName("Sem clima específico e sem o manejo 3; cultura fora do sistema é ignorada")
    void rows_climateEManagementExcluidos_ignoraAsRows() throws IOException {
        List<MunicipalityWindow> rows = read("2026/2027",
                row("12016720000011", "2026", "2027", 21, 13, 3, 0, 11, 20), // irrigado com controle de geada
                row("12016720000011", "2026", "2027", 21, 13, 1, 5, 11, 20), // clima específico
                row("99999999999999", "2026", "2027", 21, 13, 1, 0, 11, 20), // cultura que não consultamos
                row("12016720000011", "2026", "2027", 20, 12, 1, 0, 12, 30));

        assertEquals(1, rows.size());
        assertEquals(RiskLevel.RISK_30, rows.get(0).window().riskAt(12));
    }

    @Test
    @DisplayName("Linha de outra safra não entra na safra pedida")
    void rows_otherSeason_ignoraARow() throws IOException {
        List<MunicipalityWindow> rows = read("2026/2027",
                row("12016720000011", "2025", "2026", 21, 13, 1, 0, 11, 20));

        assertFalse(rows.iterator().hasNext());
    }

    @Test
    @DisplayName("Café vem do arquivo de perenes, sem safra; arroz 'sem safra' dali não vira a safra do arroz")
    void rows_perennialFile_usaCropSemSeason() throws IOException {
        List<MunicipalityWindow> rows = read("PERENE",
                row("13121580048001", "", "PERENE", 13, 2, 1, 0, 24, 30),
                row("12010900000011", "", "SEM SAFRA", 20, 2, 1, 0, 24, 30));

        assertEquals(1, rows.size());
        assertEquals(ZarcCrop.COFFEE_ARABICA, rows.get(0).window().crop());
        assertEquals("PERENE", rows.get(0).window().safra());
    }

    private static final String SOY = "12016720000011";

    private static String goodRow() {
        return row(SOY, "2026", "2027", 21, 13, 1, 0, 11, 20);
    }

    /** A mesma linha com o último decêndio estragado: o número não se lê. */
    private static String badRow() {
        String line = goodRow();
        return line.substring(0, line.lastIndexOf(';')) + ";x";
    }

    /** A mesma linha com um risco que a tábua nunca publicou (25%). */
    private static String unknownRiskRow() {
        String line = goodRow();
        return line.substring(0, line.lastIndexOf(';')) + ";25";
    }

    private record Outcome(List<MunicipalityWindow> rows, ReadStats stats) {
    }

    private static Outcome readAll(int maxDiscarded, String... lines) throws IOException {
        String csv = HEADER + "\n" + String.join("\n", lines) + "\n";
        List<MunicipalityWindow> rows = new ArrayList<>();
        try (var reader = new MapaZarcSourceAdapter.CsvReader(
                new ByteArrayInputStream(csv.getBytes(StandardCharsets.UTF_8)), "2026/2027", maxDiscarded, () -> {
                })) {
            reader.rows().forEachRemaining(rows::add);
            return new Outcome(rows, reader.stats());
        }
    }

    @Test
    @DisplayName("Linha ruim (número ilegível ou risco desconhecido) é pulada e contada; as boas seguem")
    void rows_badLines_pulaEContaComoDiscarded() throws IOException {
        List<String> lines = new ArrayList<>();
        for (int i = 0; i < 300; i++) {
            lines.add(goodRow());
        }
        lines.add(150, badRow());
        lines.add(200, unknownRiskRow());

        Outcome outcome = readAll(1000, lines.toArray(String[]::new));

        assertEquals(300, outcome.rows().size());
        assertEquals(2, outcome.stats().discarded());
        assertEquals(302, outcome.stats().linesRead());
        assertEquals(300L, outcome.stats().acceptedByCrop().get(ZarcCrop.SOYBEAN));
    }

    @Test
    @DisplayName("Linha em branco no fim não é linha ruim; linha curta e não vazia é")
    void rows_blankEShortLine_ignoraBlankEContaShort() throws IOException {
        List<String> lines = new ArrayList<>();
        for (int i = 0; i < 300; i++) {
            lines.add(goodRow());
        }
        lines.add(100, "");
        lines.add(200, "só;três;células");

        Outcome outcome = readAll(1000, lines.toArray(String[]::new));

        assertEquals(300, outcome.rows().size());
        assertEquals(1, outcome.stats().discarded());
        assertEquals(301, outcome.stats().linesRead());
    }

    @Test
    @DisplayName("Linha de cultura que o sistema não consulta não conta como ruim, mesmo com número ilegível")
    void rows_otherCropComNumberIlegivel_naoContaComoBad() throws IOException {
        String other = row("99999999999999", "2026", "2027", 21, 13, 1, 0, 11, 20);
        other = other.substring(0, other.lastIndexOf(';')) + ";x";

        Outcome outcome = readAll(1000, goodRow(), other);

        assertEquals(1, outcome.rows().size());
        assertEquals(0, outcome.stats().discarded());
    }

    @Test
    @DisplayName("Linha acima do teto de tamanho conta como ilegível e a leitura segue na linha seguinte")
    void rows_lineAboveTheCap_countsAsDiscardedAndKeepsReading() throws IOException {
        List<String> lines = new ArrayList<>();
        for (int i = 0; i < 200; i++) {
            lines.add(goodRow());
        }
        lines.add(1, "x".repeat(200_000));

        Outcome outcome = readAll(1000, lines.toArray(String[]::new));

        assertEquals(200, outcome.rows().size());
        assertEquals(1, outcome.stats().discarded());
    }

    @Test
    @DisplayName("Quebras de linha CRLF e CR sozinho seguem separando as linhas")
    void rows_crlfAndLoneCr_separateLines() throws IOException {
        String csv = HEADER + "\r\n" + goodRow() + "\r\n" + goodRow() + "\r" + goodRow() + "\n";
        try (var reader = new MapaZarcSourceAdapter.CsvReader(
                new ByteArrayInputStream(csv.getBytes(StandardCharsets.UTF_8)), "2026/2027")) {
            List<MunicipalityWindow> rows = new ArrayList<>();
            reader.rows().forEachRemaining(rows::add);

            assertEquals(3, rows.size());
            assertEquals(0, reader.stats().discarded());
        }
    }

    @Test
    @DisplayName("Passou do limite de linhas descartadas: a leitura da safra é abortada")
    void rows_tooManyDiscarded_abortaASeason() {
        assertThrows(ZarcSourceFormatException.class,
                () -> readAll(2, goodRow(), badRow(), badRow(), badRow(), goodRow()));
    }

    @Test
    @DisplayName("No limite exato ainda passa (2 descartadas com limite 2, bem abaixo de 1%)")
    void rows_discardedNoLimit_aceita() throws IOException {
        List<String> lines = new ArrayList<>();
        for (int i = 0; i < 300; i++) {
            lines.add(goodRow());
        }
        lines.add(badRow());
        lines.add(badRow());

        assertEquals(300, readAll(2, lines.toArray(String[]::new)).rows().size());
    }

    @Test
    @DisplayName("Mais de 1% das linhas das culturas do sistema ruins aborta a safra ao fim da leitura")
    void rows_maisDe1PercentBad_abortaAoFinal() {
        List<String> lines = new ArrayList<>();
        for (int i = 0; i < 50; i++) {
            lines.add(goodRow());
        }
        lines.add(badRow()); // 1 em 51 = 1,96%

        assertThrows(ZarcSourceFormatException.class, () -> readAll(1000, lines.toArray(String[]::new)));
    }

    @Test
    @DisplayName("Fechar o leitor chama a limpeza do arquivo baixado, uma vez")
    void close_afterReading_chamaCleanupUmaVez() throws IOException {
        AtomicInteger cleanups = new AtomicInteger();
        String csv = HEADER + "\n" + goodRow() + "\n";
        var reader = new MapaZarcSourceAdapter.CsvReader(
                new ByteArrayInputStream(csv.getBytes(StandardCharsets.UTF_8)), "2026/2027", 1000,
                cleanups::incrementAndGet);

        reader.close();
        reader.close();

        assertEquals(1, cleanups.get());
        assertTrue(reader.stats().discarded() == 0);
    }

    @Test
    @DisplayName("Linhas reais da tábua 2026/2027: as 4 NM de Rolador não se misturam e a irrigada de feijão entra")
    void rows_realSample_mantemManagementELevel() throws IOException {
        List<MunicipalityWindow> rows = new ArrayList<>();
        try (var in = getClass().getResourceAsStream("/zarc/tabua-amostra-real.csv");
                var reader = new MapaZarcSourceAdapter.CsvReader(in, "2026/2027")) {
            reader.rows().forEachRemaining(rows::add);
            assertEquals(0, reader.stats().discarded());
        }

        assertEquals(6, rows.size());
        List<MunicipalityWindow> rolador = rows.stream().filter(r -> r.municipality().ibgeCode() == 4315958L).toList();
        assertEquals(4, rolador.size());
        // o arquivo traz as linhas em ordem 3, 4, 2, 1; cada NM guarda a janela da própria linha
        // NM1: só dec30 a dec34 em 40%; NM4: o arquivo traz 30 nos três primeiros decêndios
        assertEquals(RiskLevel.RISK_40, rolador.stream().filter(r -> r.window().managementLevel() == 1).findFirst()
                .orElseThrow().window().risks().get(29));
        assertEquals(RiskLevel.NONE, rolador.stream().filter(r -> r.window().managementLevel() == 1).findFirst()
                .orElseThrow().window().risks().get(0));
        assertEquals(RiskLevel.RISK_30, rolador.stream().filter(r -> r.window().managementLevel() == 4).findFirst()
                .orElseThrow().window().risks().get(0));
        assertEquals(RiskLevel.NONE, rolador.stream().filter(r -> r.window().managementLevel() == 2).findFirst()
                .orElseThrow().window().risks().get(0));
        assertEquals(List.of(1, 2, 3, 4), rolador.stream().map(r -> r.window().managementLevel()).sorted().toList());
        assertTrue(rolador.stream().allMatch(r -> r.window().management() == PlantingManagement.SEQUEIRO));

        MunicipalityWindow irrigated = rows.stream()
                .filter(r -> r.window().management() == PlantingManagement.IRRIGADO).findFirst().orElseThrow();
        assertEquals(ZarcCrop.BEAN_FIRST_CROP, irrigated.window().crop());
        assertEquals(null, irrigated.window().managementLevel());
        MunicipalityWindow beanRainfed = rows.stream().filter(r -> r.window().crop() == ZarcCrop.BEAN_FIRST_CROP
                && r.window().management() == PlantingManagement.SEQUEIRO).findFirst().orElseThrow();
        assertEquals(null, beanRainfed.window().managementLevel());
    }

    @Test
    @DisplayName("Cod_NM fora de 1 a 4 é linha ruim, não nível")
    void rows_invalidLevel_descartaARow() throws IOException {
        String line = goodRow().replaceFirst(";Sequeiro;;;", ";Sequeiro;;7;");
        List<String> lines = new ArrayList<>();
        for (int i = 0; i < 300; i++) {
            lines.add(goodRow());
        }
        lines.add(line);

        Outcome outcome = readAll(1000, lines.toArray(String[]::new));

        assertEquals(300, outcome.rows().size());
        assertEquals(1, outcome.stats().discarded());
    }

    @Test
    @DisplayName("Cod_NM 0 é linha sem nível, como o vazio: a tábua 2026/2027 republicada em 17/11/2026 traz o Milho 2ª Safra inteiro assim")
    void rows_levelZero_leALinhaSemNivel() throws IOException {
        String line = goodRow().replaceFirst(";Sequeiro;;;", ";Sequeiro;;0;");

        Outcome outcome = readAll(0, line);

        assertEquals(1, outcome.rows().size());
        assertEquals(0, outcome.stats().discarded());
        assertNull(outcome.rows().get(0).window().managementLevel());
    }
}
