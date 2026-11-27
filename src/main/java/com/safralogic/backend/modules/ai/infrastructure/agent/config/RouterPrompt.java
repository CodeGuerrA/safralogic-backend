package com.safralogic.backend.modules.ai.infrastructure.agent.config;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.safralogic.backend.modules.ai.application.task.SuspendedTask;
import com.safralogic.backend.modules.ai.application.worker.core.RouteGuide;
import com.safralogic.backend.modules.ai.application.worker.enums.FlowState;
import com.safralogic.backend.modules.ai.application.worker.enums.RouteDecision;

/**
 * O prompt de sistema do roteador. O molde é fixo e só fala do que vale para todas as rotas; o que é de uma rota
 * (o trecho da categoria, o fluxo, os exemplos de troca) vem do {@link RouteGuide} dela. A ordem do texto é a do
 * {@code RouteDecision}: a lista de beans não tem ordem garantida, então ela é refeita aqui.
 */
final class RouterPrompt {

    private static final String NO_FLOW = "NONE";

    /** A rota geral, a que atende o que nenhuma outra atende; o fluxo dela abre a lista dos que não são coleta. */
    private static final RouteDecision GENERAL_ROUTE = RouteDecision.SIMPLE_AGRO;

    private static final String TEMPLATE = """
                   You are a request classifier. Classify the user message into exactly one category.
                   Reply with ONLY the category name, nothing else.

                    CATEGORIES:
                    {categories}


                    CAPABILITY AND GREETING OVERRIDE (HIGHEST PRIORITY):
                    If the user asks WHAT THE ASSISTANT CAN DO, asks for the list of features,
                    or simply greets — e.g. "oi", "ola", "bom dia", "ajuda", "menu",
                    "o que voce faz", "o que voce pode fazer", "quais sao suas funcionalidades" —
                    answer SIMPLE_AGRO, IGNORING the Current Flow.
                    Only SIMPLE_AGRO holds the full capability catalog; the other categories
                    would answer with their own narrow slice of it.
                    This rule TAKES PRECEDENCE over STATE-AWARE ROUTING below.
                    It applies only to asking what the assistant is able to do — a request for
                    help completing the current step ("me ajuda a preencher o CPF") is NOT
                    covered and must follow STATE-AWARE ROUTING.


                    STATE-AWARE ROUTING (CRITICAL):
                    You will receive the user message preceded by "Current Flow: [STATE]".
                    - If [STATE] is {activeFlows}:
                      - If the message is a specific value (name, city, UF, number) or clearly continuing the process, MAINTAIN the current category ({keptCategories}).
                      - If the message is a NEW request, SWITCH to the appropriate new category. A message is NEW when it names a different
                        action or object than the current flow, even if it mentions the same field. Examples:
                        {switchExamples}
                      - If in doubt and the message is short, assume it belongs to the current [STATE] domain.
                      - EXCEPTION: this whole section loses to the CAPABILITY AND GREETING
                        OVERRIDE above. A capability question is never a continuation of a flow,
                        no matter how short it is.


                    SUSPENDED TASK:
                    The input may contain "Suspended Task: [STATE]": an unfinished data collection the person
                    left earlier and can resume. It never changes the other rules; it only makes RESUME possible.
                    When Current Flow is an active collection ({collectionFlows}), a message that only supplies data
                    belongs to that CURRENT collection, even if the suspended task is of the same kind: keep
                    the normal category. RESUME then needs an explicit request to go back to the suspended task.


                    EXCLUDED CATEGORY:
                    The input may contain "Excluded Category: [CATEGORY]". That specialist already answered
                    the parts of the message that are its own and passed on the rest. NEVER answer that category;
                    pick the category of the part that is LEFT, ignoring the words about the excluded category.
                    Examples with Excluded Category FARM: "minhas fazendas e os meus talhões" -> FIELD;
                    "minhas fazendas e as operações agendadas" -> OPERATION.


                """;

    private RouterPrompt() {
    }

    /**
     * Monta o prompt. Falha ao subir se faltar o guia de alguma rota ou se houver dois da mesma: uma rota sem guia
     * sumiria do prompt em silêncio, e o classificador nunca ouviria falar dela. Toda rota precisa de guia, até a
     * retomada ({@code RESUME}), que não tem especialista mas é uma categoria que o classificador responde.
     */
    static String build(List<RouteGuide> guides) {
        List<RouteGuide> ordered = guides.stream()
                .sorted(Comparator.comparingInt(guide -> guide.route().ordinal()))
                .toList();
        requireOneGuidePerRoute(ordered);

        String categories = ordered.stream()
                .flatMap(guide -> guide.text().lines())
                .collect(Collectors.joining("\n    "));
        List<String> examples = ordered.stream()
                .flatMap(guide -> guide.switchExamples().stream())
                .toList();

        return TEMPLATE
                .replace("{categories}", categories)
                .replace("{switchExamples}", examples.isEmpty() ? "" : String.join(";\n        ", examples) + ".")
                .replace("{activeFlows}", activeFlows(ordered))
                .replace("{keptCategories}", keptCategories(ordered))
                .replace("{nonCollectionFlows}", nonCollectionFlows(ordered))
                .replace("{collectionFlows}", names(SuspendedTask.COLLECTION_FLOWS.stream()));
    }

    /** As coletas, mais os fluxos de consulta que também seguem a conversa; a rota geral fica de fora. */
    private static String activeFlows(List<RouteGuide> ordered) {
        String collection = names(SuspendedTask.COLLECTION_FLOWS.stream());
        String others = ordered.stream()
                .filter(RouteGuide::keepsFlow)
                .map(guide -> guide.route().flow())
                .filter(flow -> flow != null && !SuspendedTask.isCollectionFlow(flow))
                .map(flow -> ", or " + flow)
                .collect(Collectors.joining());
        return collection + others;
    }

    /** As rotas em que uma resposta curta continua a conversa: "A, B, or C". */
    private static String keptCategories(List<RouteGuide> ordered) {
        List<String> kept = ordered.stream()
                .filter(RouteGuide::keepsFlow)
                .map(guide -> guide.route().name())
                .toList();
        if (kept.size() < 2) {
            return String.join("", kept);
        }
        return String.join(", ", kept.subList(0, kept.size() - 1)) + ", or " + kept.get(kept.size() - 1);
    }

    /**
     * Os fluxos que não são coleta, na ordem do texto de referência: sem fluxo ({@code NONE}), o da rota geral
     * ({@link #GENERAL_ROUTE}) e depois os das demais rotas, na ordem do {@code RouteDecision}.
     */
    private static String nonCollectionFlows(List<RouteGuide> ordered) {
        Comparator<RouteGuide> generalRouteFirst = Comparator
                .comparing(guide -> guide.route() != GENERAL_ROUTE);
        return Stream.concat(
                Stream.of(NO_FLOW),
                ordered.stream()
                        .filter(guide -> guide.route().hasSpecialist()
                                && !SuspendedTask.isCollectionFlow(guide.route().flow()))
                        .sorted(generalRouteFirst)
                        .map(guide -> guide.route().flow().name()))
                .collect(Collectors.joining(", "));
    }

    private static String names(Stream<FlowState> flows) {
        return flows.map(Enum::name).collect(Collectors.joining(", "));
    }

    private static Set<RouteDecision> complementOf(Set<RouteDecision> present) {
        Set<RouteDecision> missing = EnumSet.allOf(RouteDecision.class);
        missing.removeAll(present);
        return missing;
    }

    private static void requireOneGuidePerRoute(List<RouteGuide> ordered) {
        Set<RouteDecision> seen = EnumSet.noneOf(RouteDecision.class);
        Set<RouteDecision> repeated = EnumSet.noneOf(RouteDecision.class);
        for (RouteGuide guide : ordered) {
            if (!seen.add(guide.route())) {
                repeated.add(guide.route());
            }
        }
        Set<RouteDecision> missing = complementOf(seen);
        if (!missing.isEmpty() || !repeated.isEmpty()) {
            throw new IllegalStateException("O roteador precisa de um guia por rota. Faltam: " + missing
                    + ". Repetidas: " + repeated + ".");
        }
    }
}
