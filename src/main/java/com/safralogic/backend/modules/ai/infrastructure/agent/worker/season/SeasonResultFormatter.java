package com.safralogic.backend.modules.ai.infrastructure.agent.worker.season;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.cycle.domain.dto.SeasonResult;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.enums.CycleStatus;

/**
 * Escreve o resultado da safra para o chat. Os números já vêm calculados pelo servidor (fachada do ciclo,
 * fórmulas da Embrapa Soja): aqui só se formata, em pt-BR (R$ com vírgula decimal e ponto de milhar), e se
 * diz o que falta para a conta fechar. Sem modelo no meio: o texto sai direto ao usuário.
 */
@Component
public class SeasonResultFormatter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DecimalFormatSymbols BRAZIL = new DecimalFormatSymbols(Locale.of("pt", "BR"));

    /**
     * @param operationsLink caminho da lista de operações do talhão, para quem precisa lançar custos
     * @param seasonLink     caminho da safra do talhão, para quem precisa lançar colheita e preço
     */
    public String format(String fieldName, Cycle cycle, SeasonResult result, String operationsLink,
            String seasonLink) {
        StringBuilder text = new StringBuilder();
        text.append("## Resultado da safra — ").append(plain(cycle.getName())).append(" (").append(plain(fieldName))
                .append(")\n\n");
        text.append(situation(cycle)).append("\n\n");
        text.append("| Indicador | Valor |\n|---|---|\n");
        row(text, "Custo total", money(result.totalCost()));
        row(text, "Custo por hectare", withUnit(money(result.costPerHectare()), "/ha"));
        row(text, "Sacas colhidas", withUnit(number(result.harvestedBags()), " sc"));
        row(text, "Produtividade", withUnit(number(result.productivityBagsPerHectare()), " sc/ha"));
        row(text, "Preço da saca", money(result.salePricePerBag()));
        row(text, "Receita bruta", money(result.grossRevenue()));
        row(text, "Custo por saca", money(result.costPerBag()));
        row(text, "Lucro operacional", money(result.operationalProfit()));
        row(text, "Lucratividade", withUnit(number(result.profitabilityPercent()), "%"));
        row(text, "Ponto de equilíbrio", withUnit(number(result.breakEvenBagsPerHectare()), " sc/ha"));

        List<String> missing = whatIsMissing(result, operationsLink, seasonLink);
        if (!missing.isEmpty()) {
            text.append("\n### O que falta para fechar a conta\n");
            missing.forEach(line -> text.append("- ").append(line).append('\n'));
        }
        return text.toString().trim();
    }

    /**
     * Nome vindo do banco entra no texto como texto puro: o chat desenha Markdown, e um talhão chamado
     * "x](javascript:alert(1))" viraria link. Escapa os caracteres do Markdown e troca quebra de linha por espaço
     * (uma linha nova abriria título, lista ou outra linha da tabela).
     */
    public static String plain(String name) {
        if (name == null) {
            return "";
        }
        String text = name.replaceAll("[\\r\\n\\u2028\\u2029]+", " ").strip()
                .replaceAll("([\\\\`\\[\\]()!#|*_<>])", "\\\\$1");
        // Endereço solto vira link sozinho: quebra o "://" e o "www.".
        text = text.replaceAll("(?i)\\b(https?|ftp)://", "$1\\\\://").replaceAll("(?i)\\bwww\\.", "www\\\\.");
        // No começo da linha, "-", "+" e "1." abrem lista.
        return text.replaceFirst("^([-+])", "\\\\$1").replaceFirst("^(\\d+)([.)])", "$1\\\\$2");
    }

    private static String situation(Cycle cycle) {
        String culture = cycle.getCulture() == null || cycle.getCulture().isBlank() ? ""
                : plain(cycle.getCulture()) + ". ";
        if (cycle.getStatus() == CycleStatus.COMPLETED) {
            String end = cycle.getEndDate() == null ? "" : " em " + cycle.getEndDate().format(DATE);
            return culture + "Safra encerrada" + end + ".";
        }
        String start = cycle.getStartDate() == null ? "" : " desde " + cycle.getStartDate().format(DATE);
        return culture + "Safra em andamento" + start + ": os valores podem mudar até o encerramento.";
    }

    private static List<String> whatIsMissing(SeasonResult result, String operationsLink, String seasonLink) {
        List<String> missing = new ArrayList<>();
        if (result.operationsWithoutCost() > 0) {
            String count = result.operationsWithoutCost() == 1 ? "1 operação sem custo informado"
                    : result.operationsWithoutCost() + " operações sem custo informado";
            missing.add(count + ". [Abrir as operações](" + operationsLink + ")");
        } else if (result.totalCost() == null) {
            missing.add("Nenhuma operação com custo lançado. [Abrir as operações](" + operationsLink + ")");
        }
        if (result.harvestedBags() == null) {
            missing.add("Falta lançar a colheita (sacas colhidas). [Abrir a safra](" + seasonLink + ")");
        }
        if (result.salePricePerBag() == null) {
            missing.add("Falta informar o preço da saca, para calcular receita e lucro. [Abrir a safra]("
                    + seasonLink + ")");
        }
        return missing;
    }

    private static void row(StringBuilder text, String label, String value) {
        text.append("| ").append(label).append(" | ").append(value).append(" |\n");
    }

    private static String withUnit(String value, String unit) {
        return NOT_AVAILABLE.equals(value) ? value : value + unit;
    }

    private static final String NOT_AVAILABLE = "—";

    private static String money(BigDecimal value) {
        return value == null ? NOT_AVAILABLE : "R$ " + number(value);
    }

    private static String number(BigDecimal value) {
        return value == null ? NOT_AVAILABLE : new DecimalFormat("#,##0.00", BRAZIL).format(value);
    }
}
