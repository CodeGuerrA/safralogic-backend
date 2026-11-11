package com.safralogic.backend.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/**
 * A dependência aponta para dentro: o domínio de um módulo não importa a aplicação, a API nem a infraestrutura
 * de módulo nenhum, nem do próprio. Quem precisa recusar uma regra lança uma exceção do domínio
 * ({@code DomainRuleException}); a borda decide a resposta. Lido dos imports de src/main, sem biblioteca nova.
 */
class DomainOuterLayerIndependenceTest {

    private static final Path MODULES = Path.of("src/main/java/com/safralogic/backend/modules");
    static final Pattern OUTER_LAYER_IMPORT = Pattern.compile(
            "^import (?:static )?com\\.safralogic\\.backend\\.modules\\.[a-z]+\\.(?:application|api|infrastructure)\\.",
            Pattern.MULTILINE);

    @Test
    void domainOfEveryModule_importsNoOuterLayer() throws IOException {
        List<String> offenders;
        try (Stream<Path> files = Files.walk(MODULES)) {
            offenders = files.filter(path -> path.toString().endsWith(".java"))
                    .filter(DomainOuterLayerIndependenceTest::isDomainFile)
                    .filter(DomainOuterLayerIndependenceTest::importsOuterLayer)
                    .map(path -> MODULES.relativize(path).toString())
                    .sorted()
                    .toList();
        }

        assertThat(offenders).isEmpty();
    }

    @Test
    void outerLayerImport_ofAnyModule_isRecognised() {
        assertThat(OUTER_LAYER_IMPORT.matcher(
                "import com.safralogic.backend.modules.farm.application.exception.FarmBusinessException;\n").find())
                .isTrue();
        assertThat(OUTER_LAYER_IMPORT.matcher(
                "import com.safralogic.backend.modules.farm.domain.entity.Farm;\n"
                        + "import com.safralogic.backend.shared.exception.DomainRuleException;\n").find())
                .isFalse();
    }

    private static boolean isDomainFile(Path file) {
        Path relative = MODULES.relativize(file);
        return relative.getNameCount() > 2 && relative.getName(1).toString().equals("domain");
    }

    private static boolean importsOuterLayer(Path file) {
        try {
            return OUTER_LAYER_IMPORT.matcher(Files.readString(file)).find();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
