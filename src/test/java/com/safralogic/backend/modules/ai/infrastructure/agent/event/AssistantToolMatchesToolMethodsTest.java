package com.safralogic.backend.modules.ai.infrastructure.agent.event;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import org.junit.jupiter.api.Test;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.stereotype.Component;

/**
 * Regra de arquitetura: o nome técnico do catálogo é o nome do método {@code @Tool} que o modelo chama, e toda
 * ferramenta que publica evento está no catálogo. Sem este teste, renomear um método deixaria o campo
 * {@code tool} do evento apontando para um nome que não existe, em silêncio.
 */
class AssistantToolMatchesToolMethodsTest {

    private static final String TOOLS_PACKAGE = "com.safralogic.backend.modules.ai.infrastructure.agent.tools";
    private static final Path MAIN = Path.of("src/main/java");

    /** Ferramentas do agente de relatórios: não chamam {@code ToolCalls.track}, então não publicam evento nem cartão. */
    private static final Set<String> WITHOUT_EVENT = Set.of("getBaseContext", "getOperationLogs", "getVisitLogs");

    /** Nome da ferramenta (o {@code name} do {@code @Tool} ou, sem ele, o do método) para a classe que a declara. */
    private static Map<String, Class<?>> toolMethods() throws ClassNotFoundException {
        ClassPathScanningCandidateComponentProvider scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(Component.class));
        Map<String, Class<?>> found = new TreeMap<>();
        for (var definition : scanner.findCandidateComponents(TOOLS_PACKAGE)) {
            Class<?> type = Class.forName(definition.getBeanClassName());
            for (Method method : type.getDeclaredMethods()) {
                Tool tool = method.getAnnotation(Tool.class);
                if (tool != null) {
                    found.put(tool.name().isBlank() ? method.getName() : tool.name(), type);
                }
            }
        }
        return found;
    }

    @Test
    void assistantTool_everyConstant_temMetodoToolComMesmoNome() throws ClassNotFoundException {
        Set<String> toolNames = toolMethods().keySet();

        Set<String> withoutMethod = new TreeSet<>();
        Arrays.stream(AssistantTool.values()).filter(t -> !toolNames.contains(t.toolName()))
                .forEach(t -> withoutMethod.add(t.name() + " (" + t.toolName() + ")"));

        assertThat(withoutMethod).as("constantes do catálogo sem método @Tool de mesmo nome").isEmpty();
    }

    @Test
    void toolMethods_everyOneWithEvent_estaNoCatalogo() throws ClassNotFoundException {
        Set<String> catalog = new TreeSet<>();
        Arrays.stream(AssistantTool.values()).forEach(t -> catalog.add(t.toolName()));

        Set<String> missing = new TreeSet<>(toolMethods().keySet());
        missing.removeAll(catalog);
        missing.removeAll(WITHOUT_EVENT);

        assertThat(missing).as("métodos @Tool fora do catálogo e fora da lista sem evento").isEmpty();
    }

    @Test
    void withoutEventList_noneOfThem_chamaToolCallsTrack() throws ClassNotFoundException, IOException {
        Map<String, Class<?>> methods = toolMethods();

        for (String name : WITHOUT_EVENT) {
            Class<?> owner = methods.get(name);
            assertThat(owner).as("a exceção %s precisa existir como @Tool", name).isNotNull();
            String source = Files.readString(MAIN.resolve(owner.getName().replace('.', '/') + ".java"));
            assertThat(source).as("%s declara %s e não pode publicar evento", owner.getSimpleName(), name)
                    .doesNotContain("ToolCalls.");
        }
    }
}
