package com.safralogic.backend.modules.ai.application.port;

import com.safralogic.backend.modules.ai.application.task.SuspendedTask;
import com.safralogic.backend.modules.ai.application.worker.enums.FlowState;
import com.safralogic.backend.modules.ai.application.worker.enums.RouteDecision;

import reactor.core.publisher.Mono;

/** Tira o retrato do que a coleta aberta já reuniu e do que falta. */
public interface TaskSnapshotter {

    /** Vazio quando nada ficou pela metade ou quando o retrato falha. */
    Mono<SuspendedTask> snapshot(String userId, FlowState flow, RouteDecision route);
}
