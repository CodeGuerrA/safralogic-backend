package com.safralogic.backend.modules.visit.application.service;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.agrilibrary.domain.port.FindAgriLibraryPort;
import com.safralogic.backend.modules.visit.domain.dto.DiagnosticItemDomainRequest;
import com.safralogic.backend.modules.visit.domain.entity.VisitDiagnosticItem;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class VisitDiagnosticItemsResolver {

    private final FindAgriLibraryPort agriLibraryPort;

    public Set<VisitDiagnosticItem> resolve(List<DiagnosticItemDomainRequest> items, String usuarioId) {
        Set<VisitDiagnosticItem> result = new HashSet<>();
        items.forEach(item ->
                agriLibraryPort.findByNameAndUserId(item.name(), usuarioId)
                        .map(library -> VisitDiagnosticItem.builder()
                                .agriLibrary(library)
                                .nivel(item.nivel())
                                .build())
                        .ifPresent(result::add));
        return result;
    }
}
