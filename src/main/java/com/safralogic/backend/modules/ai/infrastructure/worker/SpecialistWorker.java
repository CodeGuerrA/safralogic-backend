package com.safralogic.backend.modules.ai.infrastructure.worker;

import java.util.List;

/**
 * Contrato para todos os workers especialistas do sistema SafraLogic.
 * Permite ao Supervisor (SpringAiAgentAdapter) disparar análises técnicas
 * sem conhecer o tipo concreto do worker.
 */
public interface SpecialistWorker {
    String executeAnalysis(String input, List<String> images);
}
