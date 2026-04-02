package com.safralogic.backend.modules.ai.application.worker;

import reactor.core.publisher.Flux;

/**
 * Common contract for agronomic specialist workers.
 *
 * query()           — direct mode: worker owns the event sink, emits tool events
 *                     and text to the frontend independently.
 *
 * queryAsSubAgent() — sub-agent mode: called by OrchestratorTools. Uses the
 *                     parent's requestId so inner tool events flow to the outer sink.
 *                     MUST NOT call toolCallEventBus.complete(parentRequestId).
 */
public interface AgentWorker {

    Flux<String> query(String message, String userId);

    Flux<String> queryAsSubAgent(String message, String userId, String parentRequestId);
}
