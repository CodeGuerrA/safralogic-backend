package com.safralogic.backend.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/**
 * Injeção só pelo construtor, um por classe ({@code @RequiredArgsConstructor} com campos {@code final}).
 * O código de produção não usa {@code @Autowired}: valor de configuração vem do record de propriedades, e
 * o que precisa de montagem própria nasce num {@code @Bean} da configuração do módulo.
 */
class ConstructorInjectionTest {

    private static final Path MAIN = Path.of("src/main/java");

    @Test
    void productionCode_neverUsesAutowired() throws IOException {
        List<String> offenders;
        try (Stream<Path> files = Files.walk(MAIN)) {
            offenders = files.filter(path -> path.toString().endsWith(".java"))
                    .filter(ConstructorInjectionTest::mentionsAutowired)
                    .map(path -> MAIN.relativize(path).toString())
                    .sorted()
                    .toList();
        }

        assertThat(offenders).isEmpty();
    }

    private static boolean mentionsAutowired(Path file) {
        try {
            return Files.readString(file).contains("Autowired");
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
