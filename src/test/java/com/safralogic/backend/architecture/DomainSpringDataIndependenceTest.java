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
 * O domínio de todo módulo não conhece a paginação do Spring Data: as portas falam {@code PageQuery} e
 * {@code PageResult} (pacote {@code shared.pagination}), e quem converte é a aplicação e a infraestrutura.
 * Lido dos imports de src/main, sem biblioteca nova.
 */
class DomainSpringDataIndependenceTest {

    private static final Path MODULES = Path.of("src/main/java/com/safralogic/backend/modules");
    private static final Pattern SPRING_DATA_IMPORT = Pattern.compile(
            "^import (?:static )?org\\.springframework\\.data\\.", Pattern.MULTILINE);

    @Test
    void domainOfEveryModule_doesNotImportSpringData() throws IOException {
        List<String> offenders;
        try (Stream<Path> files = Files.walk(MODULES)) {
            offenders = files.filter(path -> path.toString().endsWith(".java"))
                    .filter(DomainSpringDataIndependenceTest::isDomainFile)
                    .filter(DomainSpringDataIndependenceTest::importsSpringData)
                    .map(path -> MODULES.relativize(path).toString())
                    .sorted()
                    .toList();
        }

        assertThat(offenders).isEmpty();
    }

    private static boolean isDomainFile(Path file) {
        Path relative = MODULES.relativize(file);
        return relative.getNameCount() > 2 && relative.getName(1).toString().equals("domain");
    }

    private static boolean importsSpringData(Path file) {
        try {
            return SPRING_DATA_IMPORT.matcher(Files.readString(file)).find();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
