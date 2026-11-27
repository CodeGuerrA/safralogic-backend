package com.safralogic.backend.modules.ai.infrastructure.agent.worker.soilcalculation;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.agrocalculator.domain.dto.FieldFertilization;
import com.safralogic.backend.modules.agrocalculator.domain.dto.FieldGypsum;
import com.safralogic.backend.modules.agrocalculator.domain.dto.FieldLiming;
import com.safralogic.backend.modules.agrocalculator.domain.dto.FieldSoilInterpretation;
import com.safralogic.backend.modules.agrocalculator.domain.dto.LabeledAmount;
import com.safralogic.backend.modules.agrocalculator.domain.dto.SoilCalculationHistoryItem;
import com.safralogic.backend.modules.agrocalculator.domain.dto.SoilCalculationSource;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;
import com.safralogic.backend.modules.agrocalculator.domain.enums.GypsumRecommendation;
import com.safralogic.backend.modules.agrocalculator.domain.enums.SoilRegion;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.season.SeasonResultFormatter;
import com.safralogic.backend.modules.zarc.domain.dto.PlantingEvaluation;
import com.safralogic.backend.modules.zarc.domain.dto.PlantingWindowSummary;
import com.safralogic.backend.modules.zarc.domain.enums.PlantingWindowStatus;

/**
 * Monta, em Markdown, a resposta dos cálculos do solo. Os números chegam prontos das calculadoras: aqui só se
 * formata. Todo texto vindo do banco (nome do talhão, do laudo, da cultura) entra como texto puro, e cada
 * resposta diz de qual laudo e camada saiu a conta.
 */
@Component
public class SoilCalculationFormatter {

    private static final DecimalFormatSymbols BRAZIL = new DecimalFormatSymbols(Locale.of("pt", "BR"));
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DAY_MONTH = DateTimeFormatter.ofPattern("dd/MM");
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final int RESULT_FIELDS_SHOWN = 6;
    private static final String NOT_AVAILABLE = "—";

    /**
     * A próxima fase da calculadora: só a pergunta. As opções vão em botões, e o chat desenha o número, o título e o
     * detalhe de cada uma: repeti-las no texto mostraria a lista duas vezes. A pergunta cita nome vindo do banco e
     * entra como texto puro.
     */
    public String choice(String question) {
        return "**" + plain(question) + "**";
    }

    public String interpretation(String fieldName, FieldSoilInterpretation interpretation) {
        StringBuilder text = new StringBuilder();
        text.append("## Interpretação do solo — ").append(plain(fieldName)).append("\n\n");
        text.append(sourceLine(interpretation.source())).append("\n\n");
        text.append("| Atributo | Valor | Classe |\n|---|---|---|\n");
        for (FieldSoilInterpretation.AttributeClass attribute : interpretation.attributes()) {
            String classification = attribute.className() != null ? plain(attribute.className())
                    : attribute.reason() == null ? NOT_AVAILABLE : plain(attribute.reason());
            row(text, plain(attribute.label()), amount(attribute.value(), attribute.unit()), classification);
        }
        text.append("\nClasses segundo ").append(plain(interpretation.manual())).append(".");
        return text.toString();
    }

    public String fertilization(String fieldName, FieldFertilization fertilization) {
        StringBuilder text = new StringBuilder();
        text.append("## Adubação — ").append(plain(fieldName)).append("\n\n");
        text.append(sourceLine(fertilization.source())).append("\n\n");
        text.append("Recomendação do manual ").append(plain(fertilization.manual())).append(" para ")
                .append(plain(fertilization.cropLabel())).append(".\n\n");
        text.append("| Nutriente | Momento | Dose (kg/ha) | Observação |\n|---|---|---|---|\n");
        for (FieldFertilization.Dose dose : fertilization.doses()) {
            String value = dose.minimum() == null ? plain(dose.reason() == null ? NOT_AVAILABLE : dose.reason())
                    : range(dose.minimum(), dose.maximum());
            row(text, plain(dose.nutrient()), plain(dose.stage()), value, plain(dose.note()));
        }
        bullets(text, "Premissas", fertilization.assumptions());
        return text.toString().trim();
    }

    public String liming(String fieldName, FieldLiming liming) {
        StringBuilder text = new StringBuilder();
        text.append("## Calagem — ").append(plain(fieldName)).append("\n\n");
        text.append(sourceLine(liming.source())).append("\n\n");
        text.append("| Item | Valor |\n|---|---|\n");
        row(text, "Método", plain(liming.method().getMethodName()));
        row(text, "Dose", number(liming.dosePerHectareTons()) + " t/ha");
        row(text, "Área do talhão", number(liming.areaHectares()) + " ha");
        row(text, "Total para o talhão", number(liming.totalTons()) + " t");
        inputs(text, liming.inputs());
        text.append("\n**Como aplicar**\n")
                .append("- Calcário de PRNT 100%, aplicado a 0-20 cm em área total.\n")
                .append("- Com outro PRNT, divida 100 pelo PRNT e multiplique a dose.");
        source(text, liming.method());
        bullets(text, "Avisos", liming.warnings());
        return text.toString().trim();
    }

    public String gypsum(String fieldName, FieldGypsum gypsum) {
        StringBuilder text = new StringBuilder();
        text.append("## Gessagem — ").append(plain(fieldName)).append("\n\n");
        text.append(sourceLine(gypsum.source())).append("\n\n");
        text.append("| Item | Valor |\n|---|---|\n");
        row(text, "Método", plain(gypsum.method().getMethodName()));
        row(text, "Indicação", recommendation(gypsum.recommendation()));
        row(text, "Dose", number(gypsum.dosePerHectareKg()) + " kg/ha");
        row(text, "Área do talhão", number(gypsum.areaHectares()) + " ha");
        row(text, "Total para o talhão", number(gypsum.totalKg()) + " kg");
        inputs(text, gypsum.inputs());
        if (gypsum.recommendationReason() != null && !gypsum.recommendationReason().isBlank()) {
            text.append("\n").append(plain(gypsum.recommendationReason()));
        }
        source(text, gypsum.method());
        return text.toString().trim();
    }

    public String planting(String fieldName, PlantingEvaluation evaluation, String planLink) {
        String name = plain(fieldName);
        return switch (evaluation.status()) {
            case IN_WINDOW -> "A data " + date(evaluation) + " está dentro da janela de plantio do ZARC no talhão " + name
                    + ": decêndio " + evaluation.decendio() + ", risco de " + evaluation.riskPercent() + "%.\n\n"
                    + planting(evaluation);
            case OUT_OF_WINDOW -> "A data " + date(evaluation) + " está fora da janela de plantio do ZARC no talhão "
                    + name + ": o decêndio " + evaluation.decendio() + " não tem indicação de plantio.\n\n"
                    + planting(evaluation);
            case PLAN_MISSING -> "A safra em andamento do talhão " + name + " ainda não tem o grupo de cultivar do plano "
                    + "de plantio, e sem ele não sei qual linha do zoneamento conferir. Defina o plano em [Safras do talhão]("
                    + planLink + ").";
            case UNAVAILABLE -> unavailable(name, evaluation.reason());
        };
    }

    private static String planting(PlantingEvaluation evaluation) {
        StringBuilder text = new StringBuilder("| Item | Valor |\n|---|---|\n");
        row(text, "Portaria", plain(evaluation.ordinance()));
        row(text, "Safra do zoneamento", plain(evaluation.safra()));
        row(text, "Grupo de ciclo da cultivar", String.valueOf(evaluation.cultivarCycleCode()));
        row(text, "Manejo", plain(evaluation.management()));
        return text.toString().trim();
    }

    private static String unavailable(String fieldName, PlantingWindowStatus reason) {
        return "Não consegui avaliar a data no talhão " + fieldName + ": " + cause(reason) + ".";
    }

    private static String cause(PlantingWindowStatus reason) {
        return switch (reason == null ? PlantingWindowStatus.NO_WINDOW : reason) {
            case SOURCE_NOT_LOADED -> "a tabela do ZARC ainda não foi carregada neste ambiente";
            case CROP_NOT_SET -> "o talhão não tem cultura informada; preencha na ficha do talhão";
            case CROP_NOT_ZONED -> "a cultura do talhão não tem zoneamento no sistema";
            case MUNICIPALITY_NOT_FOUND -> "a fazenda não tem cidade, ou o município não consta no zoneamento; "
                    + "confira o cadastro da fazenda";
            case SOIL_DATA_MISSING -> "faltam argila, silte e areia no laudo de solo, ou eles não fecham 100%; "
                    + "revise a análise de solo do talhão";
            case SOIL_NOT_ZONABLE -> "o solo é arenoso demais para ter janela no ZARC";
            case NO_WINDOW -> "o ZARC não indica plantio nenhum para esta cultura neste município e solo";
            case CYCLE_NOT_IN_WINDOW -> "a janela do talhão não tem o grupo de ciclo escolhido na safra";
            case AVAILABLE -> "não foi possível avaliar a data";
        };
    }

    /** A janela inteira do talhão: por cultura e grupo de ciclo, os períodos com indicação e o risco de cada um. */
    public String plantingWindow(String fieldName, PlantingWindowSummary window) {
        String name = plain(fieldName);
        if (window.status() != PlantingWindowStatus.AVAILABLE) {
            return "Não consegui montar a janela de plantio do talhão " + name + ": " + cause(window.status()) + ".";
        }
        StringBuilder text = new StringBuilder("## Janela de plantio do ZARC — ").append(name).append("\n\n");
        text.append("Município: ").append(plain(window.municipality())).append(". Manejo: ")
                .append(management(window.management())).append(". Solo ").append(soilSource(window.soilSource()))
                .append(".\n");
        for (PlantingWindowSummary.Crop crop : window.crops()) {
            text.append("\n### ").append(plain(crop.name())).append(", safra ").append(plain(crop.season()))
                    .append(" (").append(plain(crop.ordinance())).append(")\n\n");
            text.append("Grupo de solo ").append(plain(crop.soilLabel()));
            if (crop.managementLevel() != null) {
                text.append(", nível de manejo NM").append(crop.managementLevel())
                        .append(crop.managementLevelAssumed() ? " (assumido: o mais restritivo, padrão do programa)" : "");
            }
            text.append(".\n");
            for (PlantingWindowSummary.Cycle cycle : crop.cycles()) {
                text.append("\n**").append(plain(cycle.label())).append("**\n\n");
                if (cycle.periods().isEmpty()) {
                    text.append("Sem indicação de plantio neste grupo de ciclo.\n");
                    continue;
                }
                text.append("| Período | Risco de perda |\n|---|---|\n");
                for (PlantingWindowSummary.Period period : cycle.periods()) {
                    row(text, period.from().format(DAY_MONTH) + " a " + period.to().format(DAY_MONTH),
                            period.riskPercent() + "%");
                }
            }
        }
        text.append("\nFonte: Tábua de Risco do ZARC, dados abertos do MAPA. Os períodos seguem os decêndios da tábua.");
        return text.toString().trim();
    }

    private static String management(String management) {
        return "IRRIGADO".equals(management) ? "irrigado" : "sequeiro";
    }

    private static String soilSource(String source) {
        return switch (source == null ? "" : source) {
            case "LAB_REPORT" -> "calculado do laudo";
            case "INFORMED" -> "informado";
            case "SAVED" -> "salvo no talhão";
            default -> "do talhão";
        };
    }

    private static String date(PlantingEvaluation evaluation) {
        return evaluation.date().format(DATE);
    }

    private static String recommendation(GypsumRecommendation recommendation) {
        return switch (recommendation) {
            case RECOMMENDED -> "Indicada";
            case NOT_RECOMMENDED -> "Não indicada";
            case UNDETERMINED -> "Indefinida";
        };
    }

    /** A referência do método num bloco próprio, separada da conta e de como aplicar. */
    private static void source(StringBuilder text, AgronomicMethod method) {
        text.append("\n\n**Fonte**\n\n");
        List<MethodSourceLines.Line> lines = MethodSourceLines.of(method);
        if (lines.isEmpty()) {
            text.append(plain(method.getSource()));
            return;
        }
        for (int i = 0; i < lines.size(); i++) {
            text.append(i == 0 ? "" : "\n").append("- **").append(plain(lines.get(i).label())).append(":** ")
                    .append(plain(lines.get(i).value()));
        }
    }

    private static String sourceLine(SoilCalculationSource source) {
        StringBuilder text = new StringBuilder("Base: laudo ").append(plain(source.reportName()));
        if (source.readAt() != null) {
            // Dois laudos podem ter o mesmo nome: a hora da leitura diz qual entrou na conta.
            text.append(" (lido em ").append(plain(source.readAt())).append(")");
        }
        text.append(", ")
                .append(plain(source.layerName())).append(", cultura ").append(plain(source.crop()));
        String region = region(source.region());
        if (region != null) {
            text.append(", região ").append(region);
        }
        return text.append(".").toString();
    }

    private static String region(SoilRegion region) {
        return switch (region) {
            case SOUTH -> "Sul (RS e SC)";
            case CERRADO -> "Cerrado";
            case MINAS_GERAIS -> "Minas Gerais";
            case SAO_PAULO -> "São Paulo";
            case UNDEFINED -> null;
        };
    }

    private static void inputs(StringBuilder text, List<LabeledAmount> inputs) {
        for (LabeledAmount input : inputs) {
            row(text, plain(input.label()), amount(input.value(), input.unit()));
        }
    }

    private static void bullets(StringBuilder text, String title, List<String> items) {
        if (items.isEmpty()) {
            return;
        }
        text.append("\n\n**").append(title).append("**\n");
        for (String item : items) {
            text.append("- ").append(plain(item)).append("\n");
        }
    }

    /** O histórico do talhão: o mais recente primeiro, com o método, a origem dos teores e o resultado gravado. */
    public String calculationHistory(String fieldName, List<SoilCalculationHistoryItem> items) {
        String name = plain(fieldName);
        if (items.isEmpty()) {
            return "O talhão " + name + " ainda não tem cálculo no histórico.";
        }
        StringBuilder text = new StringBuilder("## Histórico de cálculos — ").append(name).append("\n");
        for (SoilCalculationHistoryItem item : items) {
            text.append("\n**").append(plain(item.methodName())).append("**, ")
                    .append(item.createdAt() == null ? NOT_AVAILABLE : item.createdAt().format(DATE_TIME))
                    .append(item.generatedAutomatically() ? " (gerado pelo diagnóstico automático do laudo)" : "")
                    .append("\n\n");
            text.append("Fórmula: ").append(plain(item.formula())).append(". Fonte: ").append(plain(item.source()))
                    .append(".\n");
            if (item.reportOrigin() != null) {
                text.append("Teores de: ").append(plain(item.reportOrigin())).append(".\n");
            }
            String result = resultLine(item.result());
            if (!result.isEmpty()) {
                text.append("Resultado: ").append(result).append(".\n");
            }
        }
        return text.toString();
    }

    /** Só os valores simples do resultado gravado (número, texto, sim ou não); estruturas aninhadas ficam na tela. */
    private static String resultLine(java.util.Map<String, Object> result) {
        if (result == null) {
            return "";
        }
        return result.entrySet().stream()
                .filter(entry -> entry.getValue() instanceof Number || entry.getValue() instanceof String
                        || entry.getValue() instanceof Boolean)
                .limit(RESULT_FIELDS_SHOWN)
                .map(entry -> plain(entry.getKey()) + " " + plain(String.valueOf(entry.getValue())))
                .collect(java.util.stream.Collectors.joining(", "));
    }

    private static void row(StringBuilder text, String... cells) {
        text.append("| ").append(String.join(" | ", cells)).append(" |\n");
    }

    private static String range(BigDecimal minimum, BigDecimal maximum) {
        return maximum == null || minimum.compareTo(maximum) == 0 ? number(minimum)
                : number(minimum) + " a " + number(maximum);
    }

    private static String amount(BigDecimal value, String unit) {
        if (value == null) {
            return NOT_AVAILABLE;
        }
        return unit == null || unit.isBlank() ? number(value) : number(value) + " " + plain(unit);
    }

    private static String number(BigDecimal value) {
        if (value == null) {
            return NOT_AVAILABLE;
        }
        // HALF_UP como as calculadoras (o padrão do DecimalFormat é HALF_EVEN).
        DecimalFormat format = new DecimalFormat("#,##0.##", BRAZIL);
        format.setRoundingMode(RoundingMode.HALF_UP);
        return format.format(value);
    }

    private static String plain(String value) {
        return SeasonResultFormatter.plain(value);
    }
}
