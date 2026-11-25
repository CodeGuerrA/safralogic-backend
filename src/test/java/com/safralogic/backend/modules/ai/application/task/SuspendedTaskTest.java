package com.safralogic.backend.modules.ai.application.task;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.ai.application.worker.enums.FlowState;
import com.safralogic.backend.modules.ai.application.worker.enums.RouteDecision;

class SuspendedTaskTest {

    private static final List<CollectedItem> COLLECTED = List.of(new CollectedItem("Nome", "Fazenda Boa Vista"));
    private static final List<String> MISSING = List.of("Município");

    @Test
    void constructor_nonCollectionFlow_isRejected() {
        assertThatThrownBy(() -> new SuspendedTask(FlowState.SEASON_ACTIVE, RouteDecision.SEASON_RESULT,
                "Safra", COLLECTED, MISSING)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void constructor_emptyMissing_isRejected() {
        assertThatThrownBy(() -> new SuspendedTask(FlowState.FARM_ACTIVE, RouteDecision.FARM,
                "Fazenda", COLLECTED, List.of())).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void constructor_blankTitle_isRejected() {
        assertThatThrownBy(() -> new SuspendedTask(FlowState.FARM_ACTIVE, RouteDecision.FARM,
                " ", COLLECTED, MISSING)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void constructor_nullRoute_isRejected() {
        assertThatThrownBy(() -> new SuspendedTask(FlowState.FARM_ACTIVE, null,
                "Fazenda", COLLECTED, MISSING)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void constructor_nullCollected_isRejected() {
        assertThatThrownBy(() -> new SuspendedTask(FlowState.FARM_ACTIVE, RouteDecision.FARM,
                "Fazenda", null, MISSING)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void constructor_mutableLists_areCopied() {
        List<CollectedItem> collected = new ArrayList<>(COLLECTED);
        List<String> missing = new ArrayList<>(MISSING);
        SuspendedTask task = new SuspendedTask(FlowState.FARM_ACTIVE, RouteDecision.FARM, "Fazenda", collected,
                missing);

        collected.clear();
        missing.add("Área");

        assertThat(task.collected()).hasSize(1);
        assertThat(task.missing()).containsExactly("Município");
    }

    @Test
    void isCollectionFlow_eachFlow_onlyTheSixCollectionsCount() {
        List<FlowState> six = List.of(FlowState.REGISTRATION_ACTIVE, FlowState.FARM_ACTIVE,
                FlowState.FIELD_ACTIVE, FlowState.OPERATION_ACTIVE, FlowState.SOIL_ANALYSIS_ACTIVE,
                FlowState.VISIT_ACTIVE);

        assertThat(six).allMatch(SuspendedTask::isCollectionFlow);
        assertThat(SuspendedTask.COLLECTION_FLOWS).containsExactlyElementsOf(six);
        assertThat(SuspendedTask.isCollectionFlow(FlowState.NONE)).isFalse();
        assertThat(SuspendedTask.isCollectionFlow(FlowState.SEASON_ACTIVE)).isFalse();
        assertThat(SuspendedTask.isCollectionFlow(FlowState.SIMPLE_AGRO_ACTIVE)).isFalse();
    }
}
