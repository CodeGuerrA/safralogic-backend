package com.safralogic.backend.modules.ai.infrastructure.worker;

import org.springframework.stereotype.Component;

/**
 * Implementação da fábrica de workers especialistas por domínio.
 * Routing atual: qualquer domínio -> AgronomicExpertWorker.
 * Para adicionar novo domínio: criar novo worker que implemente SpecialistWorker,
 * injetá-lo aqui, e adicionar a lógica de seleção em createFor.
 */
@Component
public class DomainSpecialistWorkerFactory implements SpecialistWorkerFactory {

    private final AgronomicExpertWorker agronomicExpertWorker;

    public DomainSpecialistWorkerFactory(AgronomicExpertWorker agronomicExpertWorker) {
        this.agronomicExpertWorker = agronomicExpertWorker;
    }

    @Override
    public SpecialistWorker createFor(String domain) {
        return agronomicExpertWorker;
    }
}
