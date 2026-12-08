package com.safralogic.backend.modules.ai.application.task;

import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import com.safralogic.backend.modules.ai.application.worker.enums.FlowState;
import com.safralogic.backend.modules.ai.application.worker.enums.RouteDecision;

/**
 * A tarefa de coleta que ficou pela metade quando a pessoa mudou de assunto: guarda o que já foi dito e o
 * que falta, para retomar depois. Só existe se falta algo (senão não há o que retomar).
 *
 * @param flow      o fluxo de coleta que ficou aberto
 * @param route     o especialista que cuidava dele
 * @param title     como a tarefa aparece para a pessoa ("Cadastro da fazenda")
 * @param collected o que já foi informado
 * @param missing   o que ainda falta, não vazio
 */
public record SuspendedTask(
        FlowState flow,
        RouteDecision route,
        String title,
        List<CollectedItem> collected,
        List<String> missing) {

    /**
     * Os fluxos em que a pessoa preenche dados passo a passo; só eles podem ficar em espera. É a fonte única da
     * lista: o prompt do roteador a gera daqui. A ordem é a do enum.
     */
    public static final Set<FlowState> COLLECTION_FLOWS = Collections.unmodifiableSet(EnumSet.of(
            FlowState.REGISTRATION_ACTIVE, FlowState.FARM_ACTIVE, FlowState.FIELD_ACTIVE,
            FlowState.OPERATION_ACTIVE, FlowState.SOIL_ANALYSIS_ACTIVE, FlowState.VISIT_ACTIVE));

    public SuspendedTask {
        if (!isCollectionFlow(flow)) {
            throw new IllegalArgumentException("Fluxo que não é de coleta: " + flow);
        }
        if (route == null) {
            throw new IllegalArgumentException("A tarefa em espera precisa do especialista que cuidava dela");
        }
        if (collected == null) {
            throw new IllegalArgumentException("A tarefa em espera precisa da lista do que já foi informado");
        }
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("A tarefa em espera precisa de título");
        }
        if (missing == null || missing.isEmpty()) {
            throw new IllegalArgumentException("Sem o que falta não há o que retomar");
        }
        collected = List.copyOf(collected);
        missing = List.copyOf(missing);
    }

    public static boolean isCollectionFlow(FlowState flow) {
        return COLLECTION_FLOWS.contains(flow);
    }

    /**
     * Se este retrato é a mesma tarefa que {@code other}: mesma rota e, ou o mesmo título, ou tudo o que {@code other}
     * já tinha informado também está aqui. Serve à troca na retomada: os especialistas de ferramentas dividem a
     * memória, e o retrato da coleta "aberta" da mesma rota pode ser a própria tarefa retomada.
     */
    public boolean isSameTaskAs(SuspendedTask other) {
        if (other == null || route != other.route) {
            return false;
        }
        if (TaskText.key(title).equals(TaskText.key(other.title))) {
            return true;
        }
        Set<String> values = collected.stream().map(item -> TaskText.key(item.value())).collect(Collectors.toSet());
        return !other.collected.isEmpty()
                && other.collected.stream().map(item -> TaskText.key(item.value())).allMatch(values::contains);
    }
}
