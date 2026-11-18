package com.safralogic.backend.modules.ai.infrastructure.agent.tools.registration;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/**
 * Regra de fronteira: nenhuma classe do módulo {@code ai} importa os serviços de aplicação nem as portas de
 * domínio de OUTRO módulo; fala com eles só pela fachada. A única exceção é o adaptador que IMPLEMENTA uma porta
 * de saída do outro módulo ({@code ReportWorker implements ReportSynthesisPort}): ali o {@code ai} é quem serve.
 */
class ToolsDependOnFacadesOnlyTest {

    private static final Path AI = Path.of("src/main/java/com/safralogic/backend/modules/ai");
    private static final Pattern FORBIDDEN = Pattern.compile(
            "^import com\\.safralogic\\.backend\\.modules\\.(?!ai\\.)[a-z]+\\.(application\\.service|domain\\.port)\\.",
            Pattern.MULTILINE);

    @Test
    void noAiClassImportsAnotherModulesServicesOrPorts() throws IOException {
        List<String> offenders;
        try (Stream<Path> files = Files.walk(AI)) {
            offenders = files.filter(path -> path.toString().endsWith(".java")).filter(path -> {
                try {
                    String source = Files.readString(path);
                    return FORBIDDEN.matcher(source).find() && !implementsTheImportedPort(source);
                } catch (IOException e) {
                    throw new IllegalStateException(e);
                }
            }).map(Path::toString).toList();
        }

        assertThat(offenders).as("classes do ai que importam serviço ou porta de outro módulo").isEmpty();
    }

    /** O adaptador de uma porta de saída: {@code class X implements ...Port}, e só importa portas. */
    private static boolean implementsTheImportedPort(String source) {
        var matcher = FORBIDDEN.matcher(source);
        while (matcher.find()) {
            String line = source.substring(matcher.start(), source.indexOf('\n', matcher.start()));
            boolean isPort = line.contains(".domain.port.");
            String type = line.substring(line.lastIndexOf('.') + 1).replace(";", "");
            if (!isPort || !source.matches("(?s).*\\bimplements\\b[^{]*\\b" + type + "\\b.*")) {
                return false;
            }
        }
        return true;
    }
}
