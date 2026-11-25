package com.safralogic.backend.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/**
 * O assistente só alcança os cálculos (agrocalculator) e o zoneamento (zarc) pela fachada, pelos DTOs, pelos enums e
 * pelas exceções públicas deles. Os serviços de aplicação conferem o dono do talhão e escolhem o laudo; importá-los
 * direto pularia essa conferência sem nenhum teste falhar, e o modelo passaria a ver entidade ou repositório. A
 * exceção não chama nada nem carrega entidade: é como a fase pendente da calculadora (a escolha do laudo, da camada
 * ou do método) chega à ferramenta do chat, e a regra geral dos módulos já a trata como pública
 * ({@code CadastroModuleBoundariesTest}).
 */
class AiCalculationBoundariesTest {

    private static final Path AI = Path.of("src/main/java/com/safralogic/backend/modules/ai");
    private static final Pattern IMPORT = Pattern.compile(
            "^import (?:static )?com\\.safralogic\\.backend\\.modules\\.(agrocalculator|zarc)\\.([a-z]+\\.[a-z]+)",
            Pattern.MULTILINE);
    private static final Set<String> PUBLIC_LAYERS = Set.of("application.facade", "application.exception",
            "domain.dto", "domain.enums");

    @Test
    void imports_aiModule_reachAgrocalculatorAndZarcOnlyThroughFacadeDtoEnumsAndExceptions() throws IOException {
        List<String> offenders;
        try (Stream<Path> files = Files.walk(AI)) {
            offenders = files.filter(path -> path.toString().endsWith(".java")).flatMap(path -> {
                try {
                    Matcher matcher = IMPORT.matcher(Files.readString(path));
                    Stream.Builder<String> out = Stream.builder();
                    while (matcher.find()) {
                        if (!PUBLIC_LAYERS.contains(matcher.group(2))) {
                            out.add(path.getFileName() + " importa " + matcher.group());
                        }
                    }
                    return out.build();
                } catch (IOException e) {
                    throw new IllegalStateException(e);
                }
            }).toList();
        }

        assertThat(offenders).isEmpty();
    }
}
