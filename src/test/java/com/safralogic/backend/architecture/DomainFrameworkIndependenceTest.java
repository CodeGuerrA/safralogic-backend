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
 * O domínio de todo módulo não conhece framework: nada de Spring (inclusive Spring Data e a paginação, que o
 * domínio fala com {@code PageQuery} e {@code PageResult} de {@code shared.pagination}), Jakarta, JPA, AWS,
 * Jackson nem Hibernate. Quem fala com o framework é a API, a aplicação e a infraestrutura.
 * Lido dos imports de src/main, sem biblioteca nova.
 */
class DomainFrameworkIndependenceTest {

    private static final Path MODULES = Path.of("src/main/java/com/safralogic/backend/modules");
    static final Pattern FRAMEWORK_IMPORT = Pattern.compile(
            "^import (?:static )?(?:org\\.springframework|jakarta|javax\\.persistence|software\\.amazon"
                    + "|com\\.fasterxml|org\\.hibernate)\\.",
            Pattern.MULTILINE);

    @Test
    void domainOfEveryModule_doesNotImportFrameworks() throws IOException {
        List<String> offenders;
        try (Stream<Path> files = Files.walk(MODULES)) {
            offenders = files.filter(path -> path.toString().endsWith(".java"))
                    .filter(DomainFrameworkIndependenceTest::isDomainFile)
                    .filter(DomainFrameworkIndependenceTest::importsFramework)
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

    private static boolean importsFramework(Path file) {
        try {
            return FRAMEWORK_IMPORT.matcher(Files.readString(file)).find();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
