package com.safralogic.backend.modules.soilanalysis.infrastructure.pdf.redaction;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.producer.application.facade.DocumentNumberCheck;
import com.safralogic.backend.modules.producer.domain.enums.DocumentType;
import com.safralogic.backend.modules.soilanalysis.domain.enums.PersonalDataKind;
import com.safralogic.backend.modules.soilanalysis.domain.model.PersonalDataTerms;

import lombok.RequiredArgsConstructor;

/**
 * Acha dado pessoal no texto de uma página do laudo. Os padrões são estritos de propósito: laudo é cheio de número,
 * e cobrir um teor por engano muda a recomendação de adubação. CPF e CNPJ só contam com o dígito verificador certo,
 * pela mesma regra do cadastro de produtor ({@link DocumentNumberCheck}).
 *
 * <p>O contato do laboratório fica de fora: dado pessoal é o de pessoa natural (LGPD, Lei 13.709/2018, art. 5º, I,
 * https://normas.leg.br/?urn=urn:lex:br:federal:lei:2018-08-14;13709). Cobrir o rodapé "UNISC / Central Analítica
 * ... (51) 3717 7500 / central@unisc.br" trocava a página por imagem, o PDF chegava ao modelo sem texto (a API lê
 * texto e imagem de cada página: https://platform.claude.com/docs/en/build-with-claude/pdf-support) e a tabela de
 * métodos saía errada. Por isso não contam: o e-mail de caixa de função (RFC 2142, mais os nomes de uso no Brasil) e
 * o telefone fixo na mesma linha de uma marca do laboratório. Celular e e-mail com nome de pessoa seguem cobertos.
 */
@Component
@RequiredArgsConstructor
public class PersonalDataDetector {

    /** Um achado no texto da página: o tipo e o trecho [start, end). */
    public record Match(PersonalDataKind kind, int start, int end) {
    }

    // CNPJ antes do CPF na leitura: os dois são números com pontuação opcional e o dígito decide qual é.
    private static final Pattern CNPJ = Pattern.compile("(?<!\\d)\\d{2}\\.?\\d{3}\\.?\\d{3}/?\\d{4}-?\\d{2}(?!\\d)");
    private static final Pattern CPF = Pattern.compile("(?<!\\d)\\d{3}\\.?\\d{3}\\.?\\d{3}-?\\d{2}(?!\\d)");
    private static final Pattern EMAIL = Pattern.compile(
            "[A-Za-z0-9._%+-]+@[A-Za-z0-9-]+(?:\\.[A-Za-z0-9-]+)*\\.[A-Za-z]{2,}");

    /*
     * Telefone brasileiro estrito: DDD sem zero, fixo começando em 2 a 5 (8 dígitos) ou celular com 9 (9 dígitos).
     * Com o DDD entre parênteses, o resto pode vir separado por espaço; sem parênteses, o hífen entre as metades é
     * obrigatório. Uma fila de inteiros do laudo ("23 2300 2100") não vira telefone.
     */
    private static final String SUBSCRIBER = "(?:9\\d{4}|[2-5]\\d{3})";
    private static final Pattern PHONE = Pattern.compile("(?<![\\d+])(?:\\+?55[\\s-]?)?(?:"
            + "\\(\\s?[1-9]{2}\\s?\\)\\s?" + SUBSCRIBER + "[\\s-]?\\d{4}"
            + "|[1-9]{2}[\\s.-]" + SUBSCRIBER + "-\\d{4})(?!\\d)");

    /** Caixas de função (RFC 2142, https://www.rfc-editor.org/rfc/rfc2142.html) e as de uso nos laboratórios do Brasil. */
    private static final Set<String> ROLE_MAILBOXES = Set.of("info", "marketing", "sales", "support", "abuse", "noc",
            "security", "postmaster", "hostmaster", "webmaster", "www", "contato", "contact", "atendimento", "central",
            "comercial", "sac", "secretaria", "faleconosco", "laboratorio", "lab", "labsolos", "labsolo", "solos",
            "analises", "analise", "laudos", "resultados", "financeiro", "recepcao", "administracao", "adm");

    /** Marcas de instituição na linha, na forma dobrada de {@link PersonalDataTerms#fold} (sem acento nem espaço). */
    private static final List<String> INSTITUTION_MARKS = List.of("laboratorio", "centralanalitica", "universidade",
            "faculdade", "embrapa", "instituto", "fundacao", "ltda", "eireli", "www");

    /** O celular brasileiro tem o assinante começando em 9: é o que pode ser de uma pessoa da equipe. */
    private static final Pattern MOBILE = Pattern.compile("9\\d{4}[\\s-]?\\d{4}$");

    private final DocumentNumberCheck documentNumberCheck;

    public List<Match> find(String text, PersonalDataTerms terms) {
        List<Match> matches = new ArrayList<>();
        addDocuments(text, CNPJ, DocumentType.CNPJ, matches);
        addDocuments(text, CPF, DocumentType.CPF, matches);
        addAll(text, EMAIL, PersonalDataKind.EMAIL, matches);
        addAll(text, PHONE, PersonalDataKind.PHONE, matches);
        matches.removeIf(match -> isLaboratoryContact(text, match));
        addKnownTerms(text, terms, matches);
        return withoutNested(matches);
    }

    private static boolean isLaboratoryContact(String text, Match match) {
        String found = text.substring(match.start(), match.end());
        return switch (match.kind()) {
            case EMAIL -> isRoleMailbox(found);
            case PHONE -> !MOBILE.matcher(found).find() && isInstitutionLine(lineAround(text, match));
            default -> false;
        };
    }

    private static boolean isRoleMailbox(String email) {
        String local = email.substring(0, email.indexOf('@')).toLowerCase(Locale.ROOT);
        return ROLE_MAILBOXES.contains(local);
    }

    private static boolean isInstitutionLine(String line) {
        String folded = PersonalDataTerms.fold(line);
        if (INSTITUTION_MARKS.stream().anyMatch(folded::contains)) {
            return true;
        }
        Matcher email = EMAIL.matcher(line);
        while (email.find()) {
            if (isRoleMailbox(email.group())) {
                return true;
            }
        }
        return false;
    }

    private static String lineAround(String text, Match match) {
        int start = text.lastIndexOf('\n', match.start()) + 1;
        int end = text.indexOf('\n', match.end());
        return text.substring(start, end < 0 ? text.length() : end);
    }

    private void addDocuments(String text, Pattern candidate, DocumentType expected, List<Match> matches) {
        Matcher matcher = candidate.matcher(text);
        while (matcher.find()) {
            boolean valid = documentNumberCheck.parse(matcher.group())
                    .filter(document -> document.type() == expected)
                    .isPresent();
            if (valid) {
                matches.add(new Match(PersonalDataKind.valueOf(expected.name()), matcher.start(), matcher.end()));
            }
        }
    }

    private static void addAll(String text, Pattern pattern, PersonalDataKind kind, List<Match> matches) {
        Matcher matcher = pattern.matcher(text);
        while (matcher.find()) {
            matches.add(new Match(kind, matcher.start(), matcher.end()));
        }
    }

    /**
     * O termo casa na forma dobrada (sem acento, caixa nem espaço), e o trecho achado tem que começar e terminar em
     * fronteira de palavra no texto original: "Boa Vista" não cobre "Boa Vistanova".
     */
    private static void addKnownTerms(String text, PersonalDataTerms terms, List<Match> matches) {
        if (terms.isEmpty()) {
            return;
        }
        FoldedText folded = FoldedText.of(text);
        for (String phrase : terms.phrases()) {
            String needle = PersonalDataTerms.fold(phrase);
            for (int at = folded.text().indexOf(needle); at >= 0; at = folded.text().indexOf(needle, at + 1)) {
                int start = folded.originalIndex(at);
                int end = folded.originalIndex(at + needle.length() - 1) + 1;
                if (isWordBoundary(text, start - 1) && isWordBoundary(text, end)) {
                    matches.add(new Match(PersonalDataKind.KNOWN_TERM, start, end));
                }
            }
        }
    }

    private static boolean isWordBoundary(String text, int index) {
        return index < 0 || index >= text.length() || !Character.isLetterOrDigit(text.charAt(index));
    }

    /** "Boa Vista" dentro de "Fazenda Boa Vista" é o mesmo achado: fica o trecho de fora. */
    private static List<Match> withoutNested(List<Match> matches) {
        List<Match> sorted = matches.stream()
                .sorted(Comparator.comparingInt(Match::start).thenComparing(Match::end, Comparator.reverseOrder()))
                .toList();
        List<Match> kept = new ArrayList<>();
        for (Match match : sorted) {
            boolean nested = kept.stream().anyMatch(outer -> outer.start() <= match.start() && match.end() <= outer.end());
            if (!nested) {
                kept.add(match);
            }
        }
        return kept;
    }

    /** O texto na forma de {@link PersonalDataTerms#fold}, com a posição de cada letra no texto original. */
    private record FoldedText(String text, int[] originalIndexes) {

        static FoldedText of(String original) {
            StringBuilder folded = new StringBuilder();
            List<Integer> indexes = new ArrayList<>();
            for (int i = 0; i < original.length(); i++) {
                String piece = PersonalDataTerms.fold(String.valueOf(original.charAt(i)));
                for (int j = 0; j < piece.length(); j++) {
                    folded.append(piece.charAt(j));
                    indexes.add(i);
                }
            }
            return new FoldedText(folded.toString(), indexes.stream().mapToInt(Integer::intValue).toArray());
        }

        int originalIndex(int foldedIndex) {
            return originalIndexes[foldedIndex];
        }
    }
}
