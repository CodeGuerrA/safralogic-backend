package com.safralogic.backend.modules.agrocalculator.application.service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.IntPredicate;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.agrocalculator.application.exception.SoilCalculationUnavailableException;
import com.safralogic.backend.modules.agrocalculator.application.exception.SoilChoiceRequiredException;
import com.safralogic.backend.modules.agrocalculator.domain.dto.SoilChoiceOption;
import com.safralogic.backend.modules.agrocalculator.domain.dto.SoilChoiceToken;
import com.safralogic.backend.modules.agrocalculator.domain.dto.SoilSelection;
import com.safralogic.backend.modules.agrocalculator.domain.enums.SoilChoicePhase;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilReportOrigin;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.soilanalysis.application.facade.SoilAnalysisRecordReader;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysisLayer;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ConsistencyStatus;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ExtractionStatus;
import com.safralogic.backend.shared.util.NamedPhrase;

import lombok.RequiredArgsConstructor;

/**
 * As fases da calculadora do talhão, na ordem da tela: o laudo lido é sempre escolhido pela pessoa (mesmo quando há
 * um só), a camada só quando o talhão tem mais de uma na profundidade da conta, e a camada escolhida precisa ser
 * consistente. Faltando escolha, {@link SoilChoiceRequiredException} leva as opções (título e detalhe, na ordem em que
 * a tela as numera); o que falta no laudo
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

        /** O dia e a hora da leitura do laudo, como a lista de escolha mostra; nulo sem data. */
        String readAt() {
            return SoilReportPicker.readAt(report);
        }
    }

    /** Um laudo lido com as camadas do talhão que servem à conta. */
    private record Offer(SoilAnalysis report, List<SoilAnalysisLayer> layers) {
    }

    /** Um laudo do talhão que não serve à conta e o porquê, para a pergunta citar em vez de sumir com ele. */
    private record Excluded(SoilAnalysis report, String reason) {
    }

    /** Os laudos que servem à conta e os que ficaram de fora, com o motivo. */
    private record Offers(List<Offer> usable, List<Excluded> excluded) {
    }

    /** "27/08/2026, 10h09": o dia e a hora da leitura, como a pessoa os lê. */
    private static final DateTimeFormatter READ_AT = DateTimeFormatter.ofPattern("dd/MM/yyyy, HH'h'mm");
    private static final String RECOMMENDED = "Recomendada";
    /** O que o botão antigo mandava depois do nome da camada: ainda vale, porque a conversa guarda o pedido. */
    private static final Pattern LEGACY_RECOMMENDED = Pattern.compile("(?i)\\s*\\(recomendada\\)$");
    private final SoilAnalysisRecordReader soilAnalysis;

    /**
     * O laudo e a camada escolhidos, entre os do dono. O talhão vem sempre do dono (a facade do laudo confere), e a
     * escolha é o número da lista ou o título, nunca um id: texto que não casa com uma opção reabre a mesma lista.
     */
    Picked pick(Field field, String userId, Depth depth, SoilSelection selection) {
        String name = field.getIdentification();
        Offers found = offers(field, userId, depth);
        List<Offer> offers = found.usable();
        List<SoilChoiceOption> reportOptions = offers.stream().map(o -> reportOption(o.report())).toList();
        String reportQuestion = "Qual laudo " + NamedPhrase.of("do talhão", name)
                + " você quer usar?" + leftOut(found.excluded());
        if (isBlank(selection.report())) {
            throw new SoilChoiceRequiredException(SoilChoicePhase.REPORT, reportQuestion, reportOptions);
        }
        OptionalInt index = chosen(selection.report(), reportOptions,
                offers.stream().map(o -> o.report().getFileName()).toList());
        if (index.isEmpty()) {
            // O laudo pedido existe, mas não serve a esta conta: o motivo vem antes das opções que servem.
            Optional<Excluded> unusable = excludedNamed(selection.report(), found.excluded());
            String why = unusable.map(e -> "O " + reportRef(e.report()) + " " + e.reason() + ". ")
                    .orElse("Não achei esse laudo entre os " + NamedPhrase.of("do talhão", name) + ". ");
            throw new SoilChoiceRequiredException(SoilChoicePhase.REPORT,
                    why + "Qual laudo " + NamedPhrase.of("do talhão", name) + " você quer usar?", reportOptions);
        }
        Offer offer = offers.get(index.getAsInt());
        SoilAnalysisLayer layer = layer(offer, depth, selection, name);
        Picked picked = new Picked(offer.report(), layer);
        requireConsistent(picked, name);
        return picked;
    }

    /**
     * Os laudos lidos, do mais recente ao mais antigo, que têm camada do talhão na profundidade da conta; e os outros
     * laudos do talhão (os que a aba mostra), cada um com o motivo de não servir.
     */
    private Offers offers(Field field, String userId, Depth depth) {
        String name = field.getIdentification();
        List<SoilAnalysis> all = soilAnalysis.listByField(field.getId(), Pageable.unpaged(), userId).getContent()
                .stream()
                .sorted(Comparator.comparing(SoilAnalysis::getCreatedAt,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();
        List<Excluded> excluded = new ArrayList<>();
        List<SoilAnalysis> reports = new ArrayList<>();
        for (SoilAnalysis report : all) {
            if (report.getExtractionStatus() == ExtractionStatus.EXTRACTED
                    || report.getExtractionStatus() == ExtractionStatus.REVIEWED) {
                reports.add(report);
            } else {
                excluded.add(new Excluded(report, report.getExtractionStatus() == ExtractionStatus.FAILED
                        ? "não entra: a leitura do laudo falhou; reprocesse na aba do talhão"
                        : "não entra: a leitura do laudo ainda não terminou"));
            }
        }
        if (reports.isEmpty()) {
            throw new SoilCalculationUnavailableException(NamedPhrase.of("O talhão", name)
                    + " ainda não tem laudo de solo lido. "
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
            } else if (ofField.isEmpty()) {
                excluded.add(new Excluded(report, "não entra: as amostras dele ainda não foram ligadas a este talhão"));
            } else {
                excluded.add(new Excluded(report, "não tem a camada de " + (depth == Depth.SUBSURFACE
                        ? "20 a 40 cm, que a gessagem usa" : "0 a 20 cm, que a calagem usa")));
            }
        }
        if (!offers.isEmpty()) {
            return new Offers(offers, excluded);
        }
        if (!anyLinked) {
            throw new SoilCalculationUnavailableException("O laudo " + NamedPhrase.of("do talhão", name)
                    + " tem amostras que ainda "
                    + "não foram ligadas a um talhão. Ligue a amostra na revisão da análise de solo.");
        }
        throw new SoilCalculationUnavailableException("O laudo " + NamedPhrase.of("do talhão", name)
                + " não tem a camada de "
                + (depth == Depth.SUBSURFACE ? "20 a 40 cm que o gesso usa" : "0 a 20 cm que a calagem usa")
                + ". Informe a profundidade da amostra na revisão da análise de solo.");
    }

    /** A frase que cita os laudos do talhão fora da lista, com o motivo; vazia quando todos servem. */
    private static String leftOut(List<Excluded> excluded) {
        StringBuilder text = new StringBuilder();
        for (Excluded item : excluded) {
            String reason = item.reason().startsWith("não entra") ? item.reason() : "não entra: " + item.reason();
            text.append(" O ").append(reportRef(item.report())).append(' ').append(reason).append('.');
        }
        return text.toString();
    }

    /**
     * O laudo citado pelo nome do arquivo, entre aspas: sem elas, "O laudo laudo-real-laboratorio.pdf" repete a palavra.
     * Fonte única das frases que citam o arquivo.
     */
    private static String reportRef(SoilAnalysis report) {
        return "laudo \"" + report.getFileName() + "\"";
    }

    /** O laudo fora da lista que a pessoa citou pelo nome do arquivo, quando é um só. */
    private static Optional<Excluded> excludedNamed(String typed, List<Excluded> excluded) {
        List<Excluded> named = excluded.stream()
                .filter(e -> e.report().getFileName() != null && normalize(e.report().getFileName()).equals(normalize(typed)))
                .toList();
        return named.size() == 1 ? Optional.of(named.get(0)) : Optional.empty();
    }

    /** Uma camada só é usada sem perguntar; com mais de uma, a pessoa escolhe, como na tela. */
    private static SoilAnalysisLayer layer(Offer offer, Depth depth, SoilSelection selection, String fieldName) {
        List<SoilAnalysisLayer> layers = offer.layers();
        if (layers.size() == 1) {
            return layers.getFirst();
        }
        boolean markSurface = depth == Depth.ANY && layers.stream().filter(l -> l.isDepth(0, 20)).count() == 1;
        List<SoilChoiceOption> options = layers.stream()
                .map(l -> new SoilChoiceOption(describe(l), markSurface && l.isDepth(0, 20) ? RECOMMENDED : null))
                .toList();
        String question = "Qual camada do " + reportRef(offer.report()) + " " + NamedPhrase.of("do talhão", fieldName)
                + " você quer usar?";
        if (isBlank(selection.layer())) {
            throw new SoilChoiceRequiredException(SoilChoicePhase.LAYER, question, options);
        }
        List<String> aliases = layers.stream()
                .map(l -> isBlank(l.getSampleLabel()) ? describe(l) : "amostra " + l.getSampleLabel()).toList();
        return layers.get(chosen(selection.layer(), options, aliases).orElseThrow(
                () -> new SoilChoiceRequiredException(SoilChoicePhase.LAYER, "Não achei essa camada. " + question,
                        options)));
    }

    /**
     * A opção escolhida: o título primeiro (o botão manda o título, e ele não muda se chegar laudo novo); com títulos
     * repetidos, o título com a posição ("laudo.pdf (2º da lista)"); depois o apelido quando é de uma opção só; por
     * último o número, que é a posição que a tela desenhou ao lado da opção. Os botões antigos, com o número na frente
     * e "(recomendada)" atrás, continuam valendo.
     */
    private static OptionalInt chosen(String typed, List<SoilChoiceOption> options, List<String> aliases) {
        List<String> titles = titles(options);
        // O texto exato de um botão ("laudo.pdf, lido em 27/08/2026, 10h09") acha a opção dele, sem caixa nem acento.
        String token = normalize(typed);
        OptionalInt byToken = only(options.size(), i -> normalize(SoilChoiceToken.of(options, i)).equals(token));
        if (byToken.isPresent()) {
            return byToken;
        }
        Optional<SoilChoiceToken.Place> place = SoilChoiceToken.parsePlace(typed);
        if (place.isPresent()) {
            int index = place.get().index();
            boolean sameTitle = index >= 0 && index < titles.size()
                    && normalize(titles.get(index)).equals(normalize(place.get().title()));
            return sameTitle ? OptionalInt.of(index) : OptionalInt.empty();
        }
        String key = normalize(typed);
        OptionalInt byTitle = only(titles.size(), i -> normalize(titles.get(i)).equals(key));
        if (byTitle.isPresent()) {
            return byTitle;
        }
        String name = normalize(LEGACY_RECOMMENDED.matcher(withoutNumber(typed.strip())).replaceFirst(""));
        OptionalInt byName = only(titles.size(), i -> normalize(titles.get(i)).equals(name));
        if (byName.isPresent()) {
            return byName;
        }
        OptionalInt byAlias = only(aliases.size(), i -> normalize(aliases.get(i)).equals(key));
        if (byAlias.isPresent()) {
            return byAlias;
        }
        OptionalInt number = SoilChoiceToken.parseNumber(typed);
        if (number.isPresent() && number.getAsInt() >= 1 && number.getAsInt() <= titles.size()) {
            return OptionalInt.of(number.getAsInt() - 1);
        }
        return OptionalInt.empty();
    }

    /** O índice que satisfaz o teste, só quando é um só: apelido repetido não escolhe nada. */
    private static OptionalInt only(int size, IntPredicate test) {
        int[] matches = IntStream.range(0, size).filter(test).toArray();
        return matches.length == 1 ? OptionalInt.of(matches[0]) : OptionalInt.empty();
    }

    private static List<String> titles(List<SoilChoiceOption> options) {
        return options.stream().map(SoilChoiceOption::title).toList();
    }

    /**
     * O arquivo no título e a leitura no detalhe, com o dia e a hora: é a hora que distingue o mesmo arquivo lido duas
     * vezes. A leitura é gravada em horário de Brasília (BrazilDateTime.nowDateTime()): não há fuso a converter.
     */
    private static SoilChoiceOption reportOption(SoilAnalysis report) {
        String readAt = readAt(report);
        String detail = readAt == null ? "Sem data de leitura" : "Lido em " + readAt;
        return new SoilChoiceOption(report.getFileName(), detail);
    }

    /** "Lido" é a leitura do laudo (extração); sem ela, vale o envio. Nulo quando o laudo não tem nenhuma das duas. */
    private static String readAt(SoilAnalysis report) {
        LocalDateTime readAt = report.getExtractedAt() != null ? report.getExtractedAt() : report.getCreatedAt();
        return readAt == null ? null : readAt.format(READ_AT);
    }

    private static String withoutNumber(String label) {
        return label.replaceFirst("^\\d+\\. ", "");
    }

    private static String normalize(String text) {
        return SoilChoiceToken.normalize(text);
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
            throw new SoilCalculationUnavailableException("A " + picked.layerName() + " do laudo " + NamedPhrase.of("do talhão", fieldName)
                    + " tem teores que não batem com o laudo ou fora do plausível. Revise a camada "
                    + "na revisão da análise de solo antes de calcular.");
        }
    }
}
