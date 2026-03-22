package com.safralogic.backend.modules.ai.infrastructure.adapter.factory;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.infrastructure.adapter.workers.AgronomicExpertWorker;

/**
 * Implementação da fábrica de workers especialistas por domínio.
 * Routing atual: "soil" -> AgronomicExpertWorker (padrão para qualquer domínio).
 * Para adicionar novo domínio: criar novo worker que implemente SpecialistWorker,
 * injetá-lo aqui, e adicionar o case no switch.
 */
@Component
public class DomainSpecialistWorkerFactory implements SpecialistWorkerFactory {

    private final AgronomicExpertWorker agronomicExpertWorker;

    public DomainSpecialistWorkerFactory(AgronomicExpertWorker agronomicExpertWorker) {
        this.agronomicExpertWorker = agronomicExpertWorker;
    }

    @Override
    public SpecialistWorker createFor(String domain) {
        return switch (domain) {
            case "soil" -> agronomicExpertWorker;
            default     -> agronomicExpertWorker;
        };
    }
}
