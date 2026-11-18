package com.safralogic.backend.modules.ai.infrastructure.agent.worker.season;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.cycle.domain.dto.SeasonResult;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.enums.CycleStatus;

/**
 * O texto do resultado da safra no chat: números em pt-BR (R$ com ponto de milhar e vírgula decimal) e, quando
 * a conta não fecha, o que falta e o link. Os números já chegam calculados; aqui só se confere o formato.
 */
class SeasonResultFormatterTest {

    private static final String OPERATIONS = "/talhoes/3?aba=operacoes";
    private static final String SEASON = "/talhoes/3?aba=safras";

    private final SeasonResultFormatter formatter = new SeasonResultFormatter();

    private static Cycle cycle(CycleStatus status) {
        return Cycle.builder().id(1L).name("Safra Soja 2025/26").culture("Soja").status(status)
                .startDate(LocalDate.of(2025, 10, 1))
                .endDate(status == CycleStatus.COMPLETED ? LocalDate.of(2026, 4, 20) : null).build();
    }

    private static SeasonResult closed() {
        return SeasonResult.calculate(new BigDecimal("15339.50"), 0, new BigDecimal("10"), new BigDecimal("500"),
                new BigDecimal("70"), null);
    }

    @Test
    void closedAccount_isFormattedInPtBr_withCurrencyAndDecimalComma() {
        String text = formatter.format("Talhão 1", cycle(CycleStatus.COMPLETED), closed(), OPERATIONS, SEASON);

        assertThat(text).contains("## Resultado da safra — Safra Soja 2025/26 (Talhão 1)")
                .contains("| Custo total | R$ 15.339,50 |")
                .contains("| Custo por hectare | R$ 1.533,95/ha |")
                .contains("| Sacas colhidas | 500,00 sc |")
                .contains("| Produtividade | 50,00 sc/ha |")
                .contains("| Preço da saca | R$ 70,00 |")
                .contains("| Receita bruta | R$ 35.000,00 |")
                .contains("| Custo por saca | R$ 30,68 |")
                .contains("| Lucro operacional | R$ 19.660,50 |")
                .contains("| Lucratividade | 56,17% |")
                .contains("| Ponto de equilíbrio | 21,91 sc/ha |")
                .contains("Safra encerrada em 20/04/2026")
                // Nenhum número no formato americano.
                .doesNotContain("15339.50").doesNotContain("19,660.50");
    }

    @Test
    void closedAccount_hasNoMissingSection() {
        String text = formatter.format("Talhão 1", cycle(CycleStatus.COMPLETED), closed(), OPERATIONS, SEASON);

        assertThat(text).doesNotContain("O que falta");
    }

    @Test
    void operationsWithoutCost_saysHowManyAndLinksToTheOperations() {
        SeasonResult result = SeasonResult.calculate(new BigDecimal("1000"), 3, new BigDecimal("10"),
                new BigDecimal("500"), new BigDecimal("70"), null);

        String text = formatter.format("Talhão 1", cycle(CycleStatus.ACTIVE), result, OPERATIONS, SEASON);

        assertThat(text).contains("### O que falta para fechar a conta")
                .contains("- 3 operações sem custo informado. [Abrir as operações](/talhoes/3?aba=operacoes)");
    }

    @Test
    void singleOperationWithoutCost_usesTheSingular() {
        SeasonResult result = SeasonResult.calculate(new BigDecimal("1000"), 1, new BigDecimal("10"),
                new BigDecimal("500"), new BigDecimal("70"), null);

        String text = formatter.format("Talhão 1", cycle(CycleStatus.ACTIVE), result, OPERATIONS, SEASON);

        assertThat(text).contains("1 operação sem custo informado").doesNotContain("1 operações");
    }

    @Test
    void missingHarvestAndPrice_areListedWithTheSeasonLink_andTheCellsShowADash() {
        SeasonResult result = SeasonResult.calculate(new BigDecimal("2500.75"), 0, new BigDecimal("10"), null, null, null);

        String text = formatter.format("Talhão 1", cycle(CycleStatus.ACTIVE), result, OPERATIONS, SEASON);

        assertThat(text).contains("| Custo total | R$ 2.500,75 |")
                .contains("| Receita bruta | — |")
                .contains("| Lucro operacional | — |")
                .contains("Falta lançar a colheita (sacas colhidas). [Abrir a safra](/talhoes/3?aba=safras)")
                .contains("Falta informar o preço da saca");
    }

    @Test
    void noCostAtAll_saysSo() {
        SeasonResult result = SeasonResult.calculate(null, 0, new BigDecimal("10"), null, null, null);

        String text = formatter.format("Talhão 1", cycle(CycleStatus.ACTIVE), result, OPERATIONS, SEASON);

        assertThat(text).contains("Nenhuma operação com custo lançado. [Abrir as operações]");
    }

    @Test
    void activeSeason_warnsThatTheValuesCanChange() {
        String text = formatter.format("Talhão 1", cycle(CycleStatus.ACTIVE), closed(), OPERATIONS, SEASON);

        assertThat(text).contains("Safra em andamento desde 01/10/2025").contains("podem mudar até o encerramento");
    }

    @Test
    void namesFromTheDatabase_areEscapedSoTheyCannotBecomeLinksOrBreakTheTable() {
        Cycle hostile = Cycle.builder().id(1L).name("Safra | *forte*\n## falso título").culture("Soja](http://x)")
                .status(CycleStatus.COMPLETED).endDate(LocalDate.of(2026, 4, 20)).build();

        String text = formatter.format("x](javascript:alert(1))", hostile, closed(), OPERATIONS, SEASON);

        // Nenhum "](" sem escape: o Markdown do chat não monta link com o nome do banco.
        assertThat(text).contains("(x\\]\\(javascript:alert\\(1\\)\\))");
        assertThat(text).doesNotContain("x](javascript");
        assertThat(text).contains("Safra \\| \\*forte\\* \\#\\# falso título");
        assertThat(text).contains("Soja\\]\\(http\\://x\\)");
        // A quebra de linha do nome não abre título novo: o cabeçalho segue numa linha só.
        assertThat(text.lines().filter(line -> line.startsWith("##")).count()).isEqualTo(1);
    }

    @Test
    void namesStartingLikeAList_orLikeALink_areNeutralised() {
        Cycle odd = Cycle.builder().id(1L).name("2. Safra").culture("- Soja").status(CycleStatus.COMPLETED)
                .endDate(LocalDate.of(2026, 4, 20)).build();

        String text = formatter.format("www.exemplo.com", odd, closed(), OPERATIONS, SEASON);

        assertThat(text).contains("\\- Soja.").doesNotContain("\n- Soja").contains("www\\.exemplo.com");
        assertThat(SeasonResultFormatter.plain("+ item")).isEqualTo("\\+ item");
        assertThat(SeasonResultFormatter.plain("3) item")).isEqualTo("3\\) item");
        assertThat(SeasonResultFormatter.plain("7. item")).isEqualTo("7\\. item");
        assertThat(SeasonResultFormatter.plain("ver https://x.com")).isEqualTo("ver https\\://x.com");
    }
}
