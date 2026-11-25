package com.safralogic.backend.modules.ai.infrastructure.agent.tools.registration;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.farm.application.facade.FarmNameLookup;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.Choices;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.NameRefs;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.producer.application.facade.ProducerReader;

import lombok.RequiredArgsConstructor;

/**
 * Acha a fazenda do usuário pelo nome digitado, só pelas fachadas dos módulos. Duas fazendas com o mesmo nome
 * aparecem como "Esperança, produtor Ana Lima" (e, se ainda repetir, com a cidade e a posição); o mesmo texto é
 * aceito de volta e escolhe aquela fazenda.
 */
@Component
@RequiredArgsConstructor
public class FarmNameResolver {

    private final FarmNameLookup farmNameLookup;
    private final ProducerReader producerReader;

    /** Fazenda achada ou o aviso; sem achado, {@code candidates} são os rótulos únicos das opções. */
    public record Resolution(Farm farm, String message, List<String> candidates) {
        public boolean found() {
            return farm != null;
        }
    }

    public Resolution resolve(String userId, String typedName) {
        Map<Long, String> producerNames = new HashMap<>();
        List<Function<Farm, String>> details = details(userId, producerNames);
        if (NameRefs.isMissing(typedName)) {
            return resolveMissing(userId, details);
        }
        NameRefs.Lookup<Farm> lookup = NameRefs.find(typedName, needle -> farmNameLookup.searchFarmsByName(needle, userId),
                Farm::getName, Farm::getId, details);

        if (lookup.found() != null) {
            return new Resolution(lookup.found(), null, List.of());
        }
        if (lookup.candidates().isEmpty()) {
            List<Farm> own = farmNameLookup.listFarms(userId, Choices.MAX_SUGGESTIONS);
            return new Resolution(null, "Fazenda '" + typedName.strip() + "' não encontrada.",
                    NameRefs.labelList(own, Farm::getName, Farm::getId, details));
        }
        return new Resolution(null, "Múltiplas fazendas encontradas para '" + typedName.strip()
                + "'. Nada foi gravado.",
                NameRefs.labelList(lookup.candidates(), Farm::getName, Farm::getId, details));
    }

    /**
     * A pessoa não disse a fazenda: com uma só, é ela; sem nenhuma, o aviso; com várias, a pergunta e até
     * {@link Choices#MAX_SUGGESTIONS} como opções.
     */
    private Resolution resolveMissing(String userId, List<Function<Farm, String>> details) {
        NameRefs.Missing<Farm> missing = NameRefs.whenMissing(farmNameLookup.listFarms(userId, Choices.MAX_SUGGESTIONS),
                "Você não tem nenhuma fazenda cadastrada.", "Qual fazenda você quer usar?",
                farms -> NameRefs.labelList(farms, Farm::getName, Farm::getId, details));
        return new Resolution(missing.only(), missing.message(), missing.labels());
    }

    /** O que diferencia duas fazendas de mesmo nome: o produtor e a cidade. */
    private List<Function<Farm, String>> details(String userId, Map<Long, String> producerNames) {
        return List.of(
                farm -> {
                    String producer = producerName(userId, farm, producerNames);
                    return producer.isBlank() ? "" : "produtor " + producer;
                },
                farm -> farm.getCity() == null || farm.getCity().isBlank() ? ""
                        : "cidade " + farm.getCity().strip());
    }

    private String producerName(String userId, Farm farm, Map<Long, String> cache) {
        if (farm.getProducerId() == null) {
            return "";
        }
        return cache.computeIfAbsent(farm.getProducerId(), producerId -> {
            try {
                String name = producerReader.findProducerById(producerId, userId).getName();
                return name == null ? "" : name;
            } catch (RuntimeException e) {
                return "";
            }
        });
    }
}
