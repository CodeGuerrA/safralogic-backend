package com.safralogic.backend.modules.agrocalculator.application.service;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.OptionalInt;
import java.util.function.Function;
import java.util.function.IntPredicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.agrocalculator.application.exception.SoilCalculationUnavailableException;
import com.safralogic.backend.modules.agrocalculator.application.exception.SoilChoiceRequiredException;
import com.safralogic.backend.modules.agrocalculator.domain.dto.SoilSelection;
import com.safralogic.backend.modules.agrocalculator.domain.enums.SoilChoicePhase;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilReportOrigin;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.soilanalysis.application.facade.SoilAnalysisRecordReader;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysisLayer;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ConsistencyStatus;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ExtractionStatus;

import lombok.RequiredArgsConstructor;

/**
 * As fases da calculadora do talhão, na ordem da tela: o laudo lido é sempre escolhido pela pessoa (mesmo quando há
 * um só), a camada só quando o talhão tem mais de uma na profundidade da conta, e a camada escolhida precisa ser
 * consistente. Faltando escolha, {@link SoilChoiceRequiredException} leva as opções numeradas; o que falta no laudo
 * vira {@link SoilCalculationUnavailableException} com o que fazer na tela.
 */
@Component
@RequiredArgsConstructor
class SoilReportPicker {

    /** A camada de que a conta parte. */
    enum Depth {
        /** Qualquer camada do talhão; a de 0 a 20 cm vem marcada como recomendada. */
        ANY,
        /** A de 0 a 20 cm, que a calagem usa. */
        SURFACE,
        /** A de 20 a 40 cm, que o gesso usa. */
        SUBSURFACE
    }

    record Picked(SoilAnalysis report, SoilAnalysisLayer layer) {
        String layerName() {
            return describe(layer);
        }
    }

    /** Um laudo lido com as camadas do talhão que servem à conta. */
    private record Offer(SoilAnalysis report, List<SoilAnalysisLayer> layers) {
    }

    private static final DateTimeFormatter READ_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter READ_TIME = DateTimeFormatter.ofPattern("HH'h'mm");
    private static final String RECOMMENDED = " (recomendada)";
    /** "2", "2.", "laudo 2", "camada 2", "opção 2", "nº 2". */
    private static final Pattern NUMBER = Pattern.compile(
            "^(?:(?:laudo|camada|amostra|op[cç][aã]o|n[ºo°]?)\\s*)?(\\d{1,3})\\.?$");

    private final SoilAnalysisRecordReader soilAnalysis;

    /**
     * O laudo e a camada escolhidos, entre os do dono. O talhão vem sempre do dono (a facade do laudo confere), e a
     * escolha é o número ou o rótulo da lista, nunca um id: texto que não casa com uma opção reabre a mesma lista.
     */
    Picked pick(Field field, String userId, Depth depth, SoilSelection selection) {
        String name = field.getIdentification();
        List<Offer> offers = offers(field, userId, depth);
        List<String> reportLabels = numbered(offers, o -> reportLabel(o.report(), offers));
        String reportQuestion = "Qual laudo do talhão " + name + " você quer usar?";
        if (isBlank(selection.report())) {
            throw new SoilChoiceRequiredException(SoilChoicePhase.REPORT, reportQuestion, reportLabels);
        }
        Offer offer = offers.get(chosen(selection.report(), reportLabels,
                offers.stream().map(o -> o.report().getFileName()).toList())
                .orElseThrow(() -> new SoilChoiceRequiredException(SoilChoicePhase.REPORT,
                        "Não achei esse laudo entre os do talhão " + name + ". " + reportQuestion, reportLabels)));
        SoilAnalysisLayer layer = layer(offer, depth, selection, name);
        Picked picked = new Picked(offer.report(), layer);
        requireConsistent(picked, name);
        return picked;
    }

    /** Os laudos lidos, do mais recente ao mais antigo, que têm camada do talhão na profundidade da conta. */
    private List<Offer> offers(Field field, String userId, Depth depth) {
        String name = field.getIdentification();
        List<SoilAnalysis> reports = soilAnalysis.listByField(field.getId(), Pageable.unpaged(), userId).getContent()
                .stream()
                .filter(r -> r.getExtractionStatus() == ExtractionStatus.EXTRACTED
                        || r.getExtractionStatus() == ExtractionStatus.REVIEWED)
                .sorted(Comparator.comparing(SoilAnalysis::getCreatedAt,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();
        if (reports.isEmpty()) {
            throw new SoilCalculationUnavailableException("O talhão " + name + " ainda não tem laudo de solo lido. "
                    + "Envie o laudo na aba Análises de solo do talhão.");
        }
        List<Offer> offers = new ArrayList<>();
        boolean anyLinked = false;
        for (SoilAnalysis report : reports) {
            List<SoilAnalysisLayer> layers = soilAnalysis.listLayers(report.getId(), userId);
            boolean multiSample = SampleField.isMultiSample(layers);
            List<SoilAnalysisLayer> ofField = layers.stream()
                    .filter(l -> field.getId().equals(SampleField.of(report, l, multiSample))).toList();
            anyLinked |= !ofField.isEmpty();
            List<SoilAnalysisLayer> usable = switch (depth) {
                case ANY -> ofField;
                case SURFACE -> ofField.stream().filter(l -> l.isDepth(0, 20)).toList();
                case SUBSURFACE -> ofField.stream().filter(l -> l.isDepth(20, 40)).toList();
            };
            if (!usable.isEmpty()) {
                offers.add(new Offer(report, usable));
            }
        }
        if (!offers.isEmpty()) {
            return offers;
        }
        if (!anyLinked) {
            throw new SoilCalculationUnavailableException("O laudo do talhão " + name + " tem amostras que ainda "
                    + "não foram ligadas a um talhão. Ligue a amostra na revisão da análise de solo.");
        }
        throw new SoilCalculationUnavailableException("O laudo do talhão " + name + " não tem a camada de "
                + (depth == Depth.SUBSURFACE ? "20 a 40 cm que o gesso usa" : "0 a 20 cm que a calagem usa")
                + ". Informe a profundidade da amostra na revisão da análise de solo.");
    }

    /** Uma camada só é usada sem perguntar; com mais de uma, a pessoa escolhe, como na tela. */
    private static SoilAnalysisLayer layer(Offer offer, Depth depth, SoilSelection selection, String fieldName) {
        List<SoilAnalysisLayer> layers = offer.layers();
        if (layers.size() == 1) {
            return layers.getFirst();
        }
        boolean markSurface = depth == Depth.ANY && layers.stream().filter(l -> l.isDepth(0, 20)).count() == 1;
        List<String> labels = numbered(layers,
                l -> describe(l) + (markSurface && l.isDepth(0, 20) ? RECOMMENDED : ""));
        String question = "Qual camada do laudo " + offer.report().getFileName() + " do talhão " + fieldName
                + " você quer usar?";
        if (isBlank(selection.layer())) {
            throw new SoilChoiceRequiredException(SoilChoicePhase.LAYER, question, labels);
        }
        List<String> aliases = layers.stream()
                .map(l -> isBlank(l.getSampleLabel()) ? describe(l) : "amostra " + l.getSampleLabel()).toList();
        return layers.get(chosen(selection.layer(), labels, aliases).orElseThrow(
                () -> new SoilChoiceRequiredException(SoilChoicePhase.LAYER, "Não achei essa camada. " + question,
                        labels)));
    }

    /**
     * A opção escolhida: o nome do rótulo primeiro, sem o número (o botão manda o rótulo, e o nome não muda se
     * chegar laudo novo); com o nome repetido, o rótulo inteiro; depois o apelido quando é de uma opção só; por último
     * o número da lista.
     */
    private static OptionalInt chosen(String typed, List<String> labels, List<String> aliases) {
        String key = normalize(typed);
        String name = normalize(withoutNumber(typed.strip()));
        OptionalInt byLabel = only(labels.size(), i -> normalize(withoutNumber(labels.get(i))).equals(name)
                || normalize(withoutNumber(labels.get(i)).replace(RECOMMENDED, "")).equals(name));
        if (byLabel.isPresent()) {
            return byLabel;
        }
        // Nome repetido (o mesmo arquivo lido duas vezes no mesmo minuto): o rótulo inteiro, com o número, desempata.
        OptionalInt byFullLabel = only(labels.size(), i -> normalize(labels.get(i)).equals(key));
        if (byFullLabel.isPresent()) {
            return byFullLabel;
        }
        OptionalInt byAlias = only(aliases.size(), i -> normalize(aliases.get(i)).equals(key));
        if (byAlias.isPresent()) {
            return byAlias;
        }
        Matcher number = NUMBER.matcher(key);
        if (number.matches()) {
            int index = Integer.parseInt(number.group(1)) - 1;
            if (index >= 0 && index < labels.size()) {
                return OptionalInt.of(index);
            }
        }
        return OptionalInt.empty();
    }

    /** O índice que satisfaz o teste, só quando é um só: apelido repetido não escolhe nada. */
    private static OptionalInt only(int size, IntPredicate test) {
        int[] matches = IntStream.range(0, size).filter(test).toArray();
        return matches.length == 1 ? OptionalInt.of(matches[0]) : OptionalInt.empty();
    }

    private static <T> List<String> numbered(List<T> items, Function<T, String> label) {
        return IntStream.range(0, items.size()).mapToObj(i -> (i + 1) + ". " + label.apply(items.get(i))).toList();
    }

    /** O arquivo e o dia da leitura; dois laudos com o mesmo arquivo no mesmo dia ganham a hora, para se distinguir. */
    private static String reportLabel(SoilAnalysis report, List<Offer> offers) {
        if (report.getCreatedAt() == null) {
            return report.getFileName() + ", sem data de leitura";
        }
        String label = report.getFileName() + ", lido em " + report.getCreatedAt().format(READ_DATE);
        boolean sameDaySameFile = offers.stream().map(Offer::report)
                .filter(other -> other != report && other.getCreatedAt() != null)
                .anyMatch(other -> other.getFileName().equals(report.getFileName())
                        && other.getCreatedAt().toLocalDate().equals(report.getCreatedAt().toLocalDate()));
        return sameDaySameFile ? label + " às " + report.getCreatedAt().format(READ_TIME) : label;
    }

    private static String withoutNumber(String label) {
        return label.replaceFirst("^\\d+\\. ", "");
    }

    private static String normalize(String text) {
        return text.strip().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").replaceAll("[.]$", "");
    }

    private static boolean isBlank(String text) {
        return text == null || text.isBlank();
    }

    private static String describe(SoilAnalysisLayer layer) {
        return SoilReportOrigin.describeLayer(layer.getDepthFromCm(), layer.getDepthToCm(), layer.getSampleLabel(),
                layer.getRowIndex());
    }

    private static void requireConsistent(Picked picked, String fieldName) {
        ConsistencyStatus status = picked.layer().getConsistencyStatus();
        if (status != null && status != ConsistencyStatus.OK && status != ConsistencyStatus.NOT_POSSIBLE) {
            throw new SoilCalculationUnavailableException("A " + picked.layerName() + " do laudo do talhão "
                    + fieldName + " tem teores que não batem com o laudo ou fora do plausível. Revise a camada "
                    + "na revisão da análise de solo antes de calcular.");
        }
    }
}
