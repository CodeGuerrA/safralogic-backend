package com.safralogic.backend.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.lang.reflect.Constructor;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.stereotype.Component;

/**
 * Injeção só pelo construtor, um por classe ({@code @RequiredArgsConstructor} com campos {@code final}).
 * O código de produção não usa {@code @Autowired}: valor de configuração vem do record de propriedades, e
 * o que precisa de montagem própria nasce num {@code @Bean} da configuração do módulo.
 */
class ConstructorInjectionTest {

    private static final Path MAIN = Path.of("src/main/java");
    private static final String BASE_PACKAGE = "com.safralogic.backend";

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

    @Test
    void everyAnnotatedBean_hasASingleConstructor() {
        // Com mais de um construtor e nenhum vazio, o Spring não sabe qual usar e a aplicação inteira não
        // sobe ("No default constructor found"). Teste de unidade não vê: monta a classe com new.
        ClassPathScanningCandidateComponentProvider scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(Component.class));

        List<String> offenders = scanner.findCandidateComponents(BASE_PACKAGE).stream()
                .map(definition -> load(definition.getBeanClassName()))
                .filter(ConstructorInjectionTest::hasNoConstructorSpringCanChoose)
                .map(Class::getName)
                .sorted()
                .toList();

        assertThat(offenders).isEmpty();
    }

    private static boolean hasNoConstructorSpringCanChoose(Class<?> type) {
        Constructor<?>[] constructors = type.getDeclaredConstructors();
        return constructors.length > 1 && Arrays.stream(constructors).noneMatch(c -> c.getParameterCount() == 0);
    }

    private static Class<?> load(String className) {
        try {
            return Class.forName(className, false, ConstructorInjectionTest.class.getClassLoader());
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }

    private static boolean mentionsAutowired(Path file) {
        try {
            return Files.readString(file).contains("Autowired");
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
