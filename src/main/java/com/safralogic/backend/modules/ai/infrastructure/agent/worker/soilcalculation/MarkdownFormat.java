package com.safralogic.backend.modules.ai.infrastructure.agent.worker.soilcalculation;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

import com.safralogic.backend.modules.ai.infrastructure.agent.worker.season.SeasonResultFormatter;

/**
 * As peças de texto que os formatadores de cálculo, de janela de plantio e de histórico dividem: linha de tabela,
 * número em pt-BR e texto vindo do banco como texto puro. Uma fonte só para cada uma.
 */
final class MarkdownFormat {

    static final String NOT_AVAILABLE = "—";

    private static final DecimalFormatSymbols BRAZIL = new DecimalFormatSymbols(Locale.of("pt", "BR"));

    private MarkdownFormat() {
    }

    static void row(StringBuilder text, String... cells) {
        text.append("| ").append(String.join(" | ", cells)).append(" |\n");
    }

    static String number(BigDecimal value) {
        if (value == null) {
            return NOT_AVAILABLE;
        }
        // HALF_UP como as calculadoras (o padrão do DecimalFormat é HALF_EVEN).
        DecimalFormat format = new DecimalFormat("#,##0.##", BRAZIL);
        format.setRoundingMode(RoundingMode.HALF_UP);
        return format.format(value);
    }

    /** Todo texto vindo do banco (nome do talhão, do laudo, da cultura) entra como texto puro, nunca como Markdown. */
    static String plain(String value) {
        return SeasonResultFormatter.plain(value);
    }
}
