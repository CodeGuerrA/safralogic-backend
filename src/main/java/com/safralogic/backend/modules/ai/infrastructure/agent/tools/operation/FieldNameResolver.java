package com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.infrastructure.agent.tools.Choices;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.Edits;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.NameRefs;
import com.safralogic.backend.modules.farm.application.facade.FarmReader;
import com.safralogic.backend.modules.field.application.facade.FieldLister;
import com.safralogic.backend.modules.field.domain.entity.Field;

import lombok.RequiredArgsConstructor;

/**
 * Acha o talhão do usuário pelo nome que ele digitou no chat. Mesma regra das
 * ferramentas de fazenda: nenhum resultado, um só ou vários; com vários, vale o
 * nome exato (sem diferenciar maiúsculas) e, se ainda sobrar mais de um, quem
 * decide é o usuário (nada é gravado no talhão errado).
 *
 * <p>
 * Dois talhões com o mesmo nome em fazendas diferentes aparecem como "Talhão 1, fazenda Boa Vista"; esse mesmo
 * texto, digitado ou clicado, é aceito e escolhe o talhão da fazenda citada.
 */
@Component
@RequiredArgsConstructor
public class FieldNameResolver {

    private static final String FARM_KEYWORD = "fazenda";

    private final FieldLister fieldLister;
    private final FarmReader farmReader;

    /**
     * Talhão achado ({@code field}) ou o aviso para o usuário ({@code message}). Sem achado, {@code candidates}
     * são os rótulos das opções para ele escolher: os que bateram com o nome ou, se nenhum bateu, alguns dos seus
     * talhões. Cada rótulo é aceito de volta por {@link #resolve}.
     */
    public record Resolution(Field field, String message, List<String> candidates) {

        public Resolution(Field field, String message) {
            this(field, message, List.of());
        }

        public boolean found() {
            return field != null;
        }
    }

    public Resolution resolve(String userId, String typedName) {
        Map<Long, String> farmNames = new HashMap<>();
        List<Field> all = fieldLister.listFields(userId);
        if (NameRefs.isMissing(typedName)) {
            return resolveMissing(userId, all, farmNames);
        }
        NameRefs.Lookup<Field> lookup = NameRefs.find(typedName, needle -> partial(all, needle), Field::getIdentification,
                Field::getId, details(userId, farmNames));

        if (lookup.found() != null) {
            return new Resolution(lookup.found(), null);
        }
        if (lookup.candidates().isEmpty()) {
            return new Resolution(null, "Talhão '" + typedName.strip() + "' não encontrado para este usuário.",
                    labels(userId, all.stream().limit(Choices.MAX_SUGGESTIONS).toList(), farmNames));
        }
        List<String> labels = labels(userId, lookup.candidates(), farmNames);
        return new Resolution(null, "Múltiplos talhões encontrados para '" + typedName.strip() + "' ("
                + String.join("; ", labels) + "). Por favor, seja mais específico (informe o nome completo ou a "
                + "fazenda). Nada foi gravado.", labels);
    }

    /**
     * A pessoa não disse o talhão: com um só, é ele; sem nenhum, o aviso; com vários, a pergunta e alguns deles
     * como opções. Nunca casa "tudo" por engano.
     */
    private Resolution resolveMissing(String userId, List<Field> all, Map<Long, String> farmNames) {
        NameRefs.Missing<Field> missing = NameRefs.whenMissing(all, "Você não tem nenhum talhão cadastrado.",
                "Qual talhão você quer usar?", fields -> labels(userId, fields, farmNames));
        return new Resolution(missing.only(), missing.message(), missing.labels());
    }

    /** O texto que {@link #resolve} aceita para este talhão e nenhum outro: único e nunca vazio. */
    public String labelOf(String userId, Field field) {
        List<Field> all = fieldLister.listFields(userId);
        return NameRefs.labelOf(field, needle -> partial(all, needle), Field::getIdentification, Field::getId,
                details(userId, new HashMap<>()));
    }

    private static List<Field> partial(List<Field> all, String typed) {
        String needle = typed.toLowerCase(Locale.ROOT);
        return all.stream().filter(f -> f.getIdentification() != null
                && f.getIdentification().toLowerCase(Locale.ROOT).contains(needle)).toList();
    }

    private List<String> labels(String userId, List<Field> fields, Map<Long, String> farmNames) {
        return NameRefs.labelList(fields, Field::getIdentification, Field::getId, details(userId, farmNames));
    }

    /** O que diferencia dois talhões de mesmo nome: a fazenda, a área e a cultura. */
    private List<Function<Field, String>> details(String userId, Map<Long, String> farmNames) {
        return List.of(
                field -> {
                    String farm = farmName(userId, field, farmNames);
                    return farm.isBlank() ? "" : FARM_KEYWORD + " " + farm;
                },
                field -> field.getArea() == null ? ""
                        : "área " + Edits.decimal(field.getArea()) + " ha",
                field -> field.getCurrentCrop() == null ? "" : "cultura " + field.getCurrentCrop());
    }

    /** O nome da fazenda do talhão (confere o dono); vazio se o talhão não tem fazenda ou ela não dá para ler. */
    public Optional<String> farmNameOf(String userId, Field field) {
        return Optional.of(farmName(userId, field, new HashMap<>())).filter(name -> !name.isBlank());
    }

    /** O nome da fazenda do talhão, pela fachada (confere o dono); vazio se não der para ler. */
    private String farmName(String userId, Field field, Map<Long, String> cache) {
        if (field.getFarmId() == null) {
            return "";
        }
        return cache.computeIfAbsent(field.getFarmId(), farmId -> {
            try {
                String name = farmReader.findFarmById(farmId, userId).getName();
                return name == null ? "" : name;
            } catch (RuntimeException e) {
                return "";
            }
        });
    }
}
