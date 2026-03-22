package com.safralogic.backend.modules.ai.infrastructure.worker;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DomainSpecialistWorkerFactoryTest {

    @Mock
    private AgronomicExpertWorker agronomicExpertWorker;

    @InjectMocks
    private DomainSpecialistWorkerFactory factory;

    @Test
    @DisplayName("Deve retornar AgronomicExpertWorker para domínio 'soil'")
    void should_return_agronomic_expert_for_soil_domain() {
        SpecialistWorker result = factory.createFor("soil");
        assertNotNull(result);
        assertSame(agronomicExpertWorker, result);
    }

    @Test
    @DisplayName("Deve retornar AgronomicExpertWorker como default para domínio desconhecido")
    void should_return_agronomic_expert_as_default_for_unknown_domain() {
        SpecialistWorker result = factory.createFor("unknown-domain");
        assertNotNull(result);
        assertSame(agronomicExpertWorker, result);
    }
}
