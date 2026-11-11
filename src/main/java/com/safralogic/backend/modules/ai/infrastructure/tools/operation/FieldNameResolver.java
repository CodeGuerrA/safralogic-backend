package com.safralogic.backend.modules.ai.infrastructure.tools.operation;

import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.field.application.facade.FieldModuleFacade;
import com.safralogic.backend.modules.field.domain.entity.Field;

import lombok.RequiredArgsConstructor;

/**
 * Acha o talhão do usuário pelo nome que ele digitou no chat. Mesma regra das
 * ferramentas de fazenda: nenhum resultado, um só ou vários; com vários, vale o
 * nome exato (sem diferenciar maiúsculas) e, se ainda sobrar mais de um, quem
 * decide é o usuário (nada é gravado no talhão errado).
 */
@Component
@RequiredArgsConstructor
public class FieldNameResolver {

    private final FieldModuleFacade fieldFacade;

    /** Talhão achado ({@code field}) ou o aviso para o usuário ({@code message}). */
    public record Resolution(Field field, String message) {
        public boolean found() {
            return field != null;
        }
    }

    public Resolution resolve(String userId, String typedName) {
        String typed = typedName == null ? "" : typedName.strip();
        String needle = typed.toLowerCase(Locale.ROOT);
        List<Field> partial = fieldFacade.listFields(null, userId, Pageable.unpaged()).getContent().stream()
                .filter(f -> f.getIdentification() != null
                        && f.getIdentification().toLowerCase(Locale.ROOT).contains(needle))
                .toList();

        if (partial.isEmpty()) {
            return new Resolution(null, "Talhão '" + typed + "' não encontrado para este usuário.");
        }

        List<Field> candidates = partial;
        if (partial.size() > 1) {
            List<Field> exact = partial.stream()
                    .filter(f -> f.getIdentification().strip().equalsIgnoreCase(typed))
                    .toList();
            if (!exact.isEmpty()) {
                candidates = exact;
            }
        }

        if (candidates.size() > 1) {
            String names = candidates.stream().map(Field::getIdentification).collect(Collectors.joining(", "));
            return new Resolution(null, "Múltiplos talhões encontrados para '" + typed + "' (" + names
                    + "). Por favor, seja mais específico (informe o nome completo ou a fazenda). Nada foi gravado.");
        }
        return new Resolution(candidates.get(0), null);
    }
}
