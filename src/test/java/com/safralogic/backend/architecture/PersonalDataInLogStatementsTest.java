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
