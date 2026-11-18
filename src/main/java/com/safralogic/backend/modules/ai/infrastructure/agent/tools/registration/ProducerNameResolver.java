package com.safralogic.backend.modules.ai.infrastructure.agent.tools.registration;

import java.util.List;
import java.util.function.Function;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.producer.application.facade.ProducerNameLookup;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.Choices;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.NameRefs;
import com.safralogic.backend.modules.producer.domain.entity.Producer;

import lombok.RequiredArgsConstructor;

/**
 * Acha o produtor do usuário pelo nome digitado (busca parcial, pela fachada). Dois produtores com o mesmo nome
 * aparecem como "Ana Lima, e-mail ana@x.com" (e, se ainda repetir, com a posição); o mesmo texto é aceito de volta.
 * O documento nunca entra no rótulo.
 */
@Component
@RequiredArgsConstructor
public class ProducerNameResolver {

    private static final List<Function<Producer, String>> DETAILS = List
            .of(producer -> producer.getEmail() == null || producer.getEmail().isBlank() ? ""
                    : String.format("e-mail %s", producer.getEmail().strip()));

    private final ProducerNameLookup producerNameLookup;

    /** Produtor achado ou o aviso; sem achado, {@code candidates} são os rótulos únicos das opções. */
    public record Resolution(Producer producer, String message, List<String> candidates) {
        public boolean found() {
            return producer != null;
        }
    }

    public Resolution resolve(String userId, String typedName) {
        NameRefs.Lookup<Producer> lookup = NameRefs.find(typedName,
                needle -> producerNameLookup.findProducersByName(userId, needle), Producer::getName, Producer::getId,
                DETAILS);
        if (lookup.found() != null) {
            return new Resolution(lookup.found(), null, List.of());
        }
        if (lookup.candidates().isEmpty()) {
            List<Producer> own = producerNameLookup.listProducers(userId, Choices.MAX_SUGGESTIONS);
            return new Resolution(null, "Não encontrei nenhum registro de produtor para '" + typedName.strip()
                    + "'. Nada foi gravado.",
                    NameRefs.labelList(own, Producer::getName, Producer::getId, DETAILS));
        }
        return new Resolution(null, "Múltiplos produtores encontrados para '" + typedName.strip()
                + "'. Nada foi gravado.",
                NameRefs.labelList(lookup.candidates(), Producer::getName, Producer::getId, DETAILS));
    }
}
