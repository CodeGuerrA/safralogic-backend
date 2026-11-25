package com.safralogic.backend.modules.visit.infrastructure.repository.mapper;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.agrilibrary.domain.entity.AgriculturalLibrary;
import com.safralogic.backend.modules.agrilibrary.domain.port.FindAgriLibraryPort;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.entity.VisitDiagnosticItem;

import lombok.RequiredArgsConstructor;

/**
 * Preenche o nome e o tipo do item da biblioteca em cada item diagnóstico da visita. O item da biblioteca mora
 * em outro módulo, então a visita guarda só o id e o nome vem da porta do módulo dele, em uma consulta para
 * todas as visitas da lista (no lugar da junção que a associação JPA fazia). Item da biblioteca excluído fica
 * sem nome, como a junção externa deixava.
 */
@Component
@RequiredArgsConstructor
public class VisitLibraryNameEnricher {

    private final FindAgriLibraryPort libraries;

    public Visit enrich(Visit visit) {
        enrichAll(List.of(visit));
        return visit;
    }

    public void enrichAll(Collection<Visit> visits) {
        List<Long> libraryIds = visits.stream()
                .flatMap(visit -> visit.getDiagnosticItems().stream())
                .map(VisitDiagnosticItem::getAgriLibraryId)
                .distinct()
                .toList();
        if (libraryIds.isEmpty()) {
            return;
        }
        Map<Long, AgriculturalLibrary> byId = libraries.findAllByIds(libraryIds).stream()
                .collect(Collectors.toMap(AgriculturalLibrary::getId, Function.identity()));
        for (Visit visit : visits) {
            Set<VisitDiagnosticItem> named = new HashSet<>();
            for (VisitDiagnosticItem item : visit.getDiagnosticItems()) {
                named.add(named(item, byId.get(item.getAgriLibraryId())));
            }
            visit.setDiagnosticItems(named);
        }
    }

    private static VisitDiagnosticItem named(VisitDiagnosticItem item, AgriculturalLibrary library) {
        if (library == null) {
            return item;
        }
        return VisitDiagnosticItem.builder()
                .id(item.getId())
                .agriLibraryId(item.getAgriLibraryId())
                .agriLibraryName(library.getName())
                .agriLibraryType(library.getType().name())
                .severity(item.getSeverity())
                .build();
    }
}
