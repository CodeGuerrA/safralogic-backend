package com.safralogic.backend.modules.ai.infrastructure.agent.config;

import static com.safralogic.backend.modules.ai.infrastructure.agent.config.RouterPromptFixtures.productionGuides;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.application.worker.core.HelpEntry;
import com.safralogic.backend.modules.ai.application.worker.core.RouteGuide;

/**
 * A ajuda é a única lista do que o assistente faz: ferramenta nova do chat sem entrada nela reprova aqui, em vez de a
 * pessoa nunca descobrir que ela existe; entrada que cita ferramenta que não existe mais reprova também.
 */
class HelpCoverageTest {

    private static final String TOOLS_PACKAGE = "com.safralogic.backend.modules.ai.infrastructure.agent.tools";

    /** Ferramentas que não são do chat: o gerador interno de relatório (agente próprio, sem rota no chat). */
    private static final Set<String> NOT_IN_THE_CHAT = Set.of(
            "ReportTools.getBaseContext", "ReportTools.getOperationLogs", "ReportTools.getVisitLogs");

    private static Set<String> chatTools() {
        ClassPathScanningCandidateComponentProvider scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(Component.class));
        Set<String> tools = new TreeSet<>();
        for (BeanDefinition definition : scanner.findCandidateComponents(TOOLS_PACKAGE)) {
            Class<?> type = classOf(definition);
            Arrays.stream(type.getDeclaredMethods())
                    .filter(method -> method.isAnnotationPresent(Tool.class))
                    .map(method -> type.getSimpleName() + "." + method.getName())
                    .forEach(tools::add);
        }
        tools.removeAll(NOT_IN_THE_CHAT);
        return tools;
    }

    private static Set<String> toolsInTheHelp() {
        return productionGuides().stream().flatMap(guide -> guide.help().stream())
                .flatMap(entry -> entry.tools().stream())
                .collect(Collectors.toCollection(TreeSet::new));
    }

    @Test
    void help_everyToolOfTheChat_hasAnEntry() {
        Set<String> withoutEntry = chatTools();
        withoutEntry.removeAll(toolsInTheHelp());

        assertThat(withoutEntry).as("ferramentas do chat sem entrada na ajuda").isEmpty();
    }

    @Test
    void help_everyToolCitedByAnEntry_exists() {
        Set<String> unknown = toolsInTheHelp();
        unknown.removeAll(chatTools());

        assertThat(unknown).as("ferramentas citadas na ajuda que não existem no chat").isEmpty();
    }

    @Test
    void help_theLotOneTools_haveEntries() {
        assertThat(toolsInTheHelp()).contains(
                "AlertTools.listAlerts", "AlertTools.countUnreadAlerts",
                "WeatherTools.assessOperationWeatherRisk", "WeatherTools.getFarmForecast",
                "InventoryTools.listInventoryItems", "InventoryTools.listStockMovements",
                "OperationCompletionTools.finalizeOperation",
                "OperationCostTools.registerOperationCost", "OperationCostLookupTools.listOperationsWithoutCost");
    }

    @Test
    void help_everyRoute_withASpecialistDeclaresItsHelp() {
        assertThat(productionGuides()).filteredOn(guide -> guide.route().hasSpecialist())
                .allSatisfy(guide -> assertThat(guide.help()).as("ajuda da rota %s", guide.route()).isNotEmpty());
    }

    @Test
    void help_exampleOfEveryEntry_isAQuotedRequestThePersonCanType() {
        productionGuides().stream().map(RouteGuide::help).flatMap(java.util.List::stream).map(HelpEntry::example)
                .forEach(example -> assertThat(example).as("exemplo").doesNotContain("\"").isNotBlank());
    }

    private static Class<?> classOf(BeanDefinition definition) {
        try {
            return Class.forName(definition.getBeanClassName());
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }
}
