package com.safralogic.backend.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/**
 * Nome de usuário e e-mail são dado pessoal: só saem em log no nível DEBUG. Em INFO, WARN e ERROR o log
 * identifica a pessoa pelo id (userId, keycloakId), que não diz quem ela é para quem lê o arquivo.
 */
class PersonalDataInLogStatementsTest {

    private static final Path MAIN = Path.of("src/main/java");

    private static final Pattern LOG_ABOVE_DEBUG = Pattern.compile("\\blog\\.(?:info|warn|error)\\((.*?)\\);",
            Pattern.DOTALL);
    private static final Pattern STRING_LITERAL = Pattern.compile("\"(?:[^\"\\\\]|\\\\.)*\"");
    private static final Pattern LABELLED_VALUE = Pattern.compile("(?i)(?:username|e-?mail|login)\\s*=\\s*\\{}");
    private static final Pattern PERSONAL_ARGUMENT = Pattern.compile("(?i)\\b(?:get)?(?:username|email)\\b");

    @Test
    void productionCode_logsNoUsernameOrEmailAboveDebug() throws IOException {
        List<String> offenders;
        try (Stream<Path> files = Files.walk(MAIN)) {
            offenders = files.filter(path -> path.toString().endsWith(".java"))
                    .flatMap(PersonalDataInLogStatementsTest::offendingStatements)
                    .sorted()
                    .toList();
        }

        assertThat(offenders).isEmpty();
    }

    /*
     * A mensagem da exceção vai para o log em WARN, com a pilha, pelo BusinessExceptionHandler. Texto fixo
     * concatenado com e-mail ou username ("... com email: " + email) leva o dado a esse log. A resposta da API
     * não muda: ela usa a chave i18n. Só esta forma é pegável sem falso positivo; o getMessage() de uma causa
     * não se distingue mecanicamente (muitas são inofensivas) e é coberto por teste de comportamento.
     */
    @Test
    void productionCode_buildsNoTextWithUsernameOrEmailForAMessage() throws IOException {
        List<String> offenders;
        try (Stream<Path> files = Files.walk(MAIN)) {
            offenders = files.filter(path -> path.toString().endsWith(".java"))
                    .flatMap(PersonalDataInLogStatementsTest::concatenatedPersonalData)
                    .sorted()
                    .toList();
        }

        assertThat(offenders).isEmpty();
    }

    @Test
    void concatenatesPersonalData_literalPlusEmailOrUsername_isCaught() {
        assertThat(CONCATENATED_PERSONAL_DATA.matcher("\"Usuário não encontrado com email: \" + email").find()).isTrue();
        assertThat(CONCATENATED_PERSONAL_DATA.matcher("\"Login \" + request.getUsername()").find()).isTrue();
        assertThat(CONCATENATED_PERSONAL_DATA.matcher("\"Falha: \" + user.email()").find()).isTrue();
    }

    @Test
    void concatenatesPersonalData_otherValuesOrWordsInTheText_areAllowed() {
        assertThat(CONCATENATED_PERSONAL_DATA.matcher("\"Usuário não encontrado: \" + userId").find()).isFalse();
        assertThat(CONCATENATED_PERSONAL_DATA.matcher("\"Erro ao atualizar email\" + suffix").find()).isFalse();
        assertThat(CONCATENATED_PERSONAL_DATA.matcher("\"email\"").find()).isFalse();
    }

    @Test
    void carriesPersonalData_labelledValueOrPersonalArgument_isCaught() {
        assertThat(carriesPersonalData("\"Usuário criado: username={}\", name")).isTrue();
        assertThat(carriesPersonalData("\"Usuário encontrado: userId={}\", userId, user.getUsername()")).isTrue();
        assertThat(carriesPersonalData("\"Falha ao criar: {}\", request.email()")).isTrue();
    }

    @Test
    void carriesPersonalData_wordInTheMessageWithoutTheValue_isAllowed() {
        assertThat(carriesPersonalData("\"Erro ao buscar usuario por email: {}\", e.getMessage(), e")).isFalse();
        assertThat(carriesPersonalData("\"Usuário criado: userId={}\", userId")).isFalse();
    }

    // Quantificadores possessivos: sem eles a alternância recursa por caractere e estoura a pilha em arquivo grande.
    private static final Pattern CONCATENATED_PERSONAL_DATA = Pattern
            .compile("\"(?:[^\"\\\\]++|\\\\.)*+\"\\s*\\+\\s*(?:\\w+\\.)*(?:get)?(?:email|username)(?:\\(\\))?\\b",
                    Pattern.CASE_INSENSITIVE);

    private static Stream<String> concatenatedPersonalData(Path file) {
        String source = read(file);
        Matcher concatenation = CONCATENATED_PERSONAL_DATA.matcher(source);
        Stream.Builder<String> offenders = Stream.builder();
        while (concatenation.find()) {
            long line = source.substring(0, concatenation.start()).lines().count() + 1;
            offenders.add(MAIN.relativize(file) + ":" + line);
        }
        return offenders.build();
    }

    private static Stream<String> offendingStatements(Path file) {
        String source = read(file);
        Matcher statement = LOG_ABOVE_DEBUG.matcher(source);
        Stream.Builder<String> offenders = Stream.builder();
        while (statement.find()) {
            if (carriesPersonalData(statement.group(1))) {
                long line = source.substring(0, statement.start()).lines().count() + 1;
                offenders.add(MAIN.relativize(file) + ":" + line);
            }
        }
        return offenders.build();
    }

    /* O valor entra no log de dois jeitos: rotulado no texto ("username={}") ou como argumento da chamada. */
    static boolean carriesPersonalData(String logArguments) {
        String withoutMessageText = STRING_LITERAL.matcher(logArguments).replaceAll("\"\"");
        return LABELLED_VALUE.matcher(logArguments).find() || PERSONAL_ARGUMENT.matcher(withoutMessageText).find();
    }

    private static String read(Path file) {
        try {
            return Files.readString(file);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
