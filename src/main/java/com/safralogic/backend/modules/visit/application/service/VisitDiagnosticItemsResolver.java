package com.safralogic.backend.modules.visit.application.service;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.agrilibrary.domain.entity.AgriculturalLibrary;
import com.safralogic.backend.modules.agrilibrary.domain.port.FindAgriLibraryPort;
import com.safralogic.backend.modules.visit.application.exception.VisitBusinessException;
import com.safralogic.backend.modules.visit.domain.dto.DiagnosticItemDomainRequest;
import com.safralogic.backend.modules.visit.domain.entity.VisitDiagnosticItem;
import com.safralogic.backend.modules.visit.domain.enums.VisitErrorCode;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class VisitDiagnosticItemsResolver {

    private final FindAgriLibraryPort agriLibraryPort;

    /** Comportamento do web: item que não existe na biblioteca do usuário é descartado em silêncio. */
    public Set<VisitDiagnosticItem> resolve(List<DiagnosticItemDomainRequest> items, String usuarioId) {
        return resolve(items, usuarioId, false);
    }

    /**
     * @param strict com a chave de envio do app (F7): item não encontrado vira 422, porque descartar
     *               calado faria a visita feita sem sinal perder o diagnóstico. A busca é sempre na
     *               biblioteca DO usuário, por id ou por nome; id de outro usuário é "não encontrado".
     */
    public Set<VisitDiagnosticItem> resolve(List<DiagnosticItemDomainRequest> items, String usuarioId,
            boolean strict) {
        Set<VisitDiagnosticItem> result = new HashSet<>();
        for (DiagnosticItemDomainRequest item : items) {
            Optional<AgriculturalLibrary> library = find(item, usuarioId);
            if (library.isPresent()) {
                AgriculturalLibrary found = library.get();
                result.add(VisitDiagnosticItem.builder().agriLibraryId(found.getId())
                        .agriLibraryName(found.getName()).agriLibraryType(found.getType().name())
                        .nivel(item.nivel()).build());
            } else if (strict) {
                throw new VisitBusinessException(VisitErrorCode.VISIT_DIAGNOSTIC_ITEM_UNRESOLVED,
                        "Item de diagnóstico não encontrado na biblioteca: "
                                + (item.libraryItemId() != null ? "id=" + item.libraryItemId() : "nome=" + item.name()));
            }
        }
        return result;
    }

    private Optional<AgriculturalLibrary> find(DiagnosticItemDomainRequest item, String usuarioId) {
        if (item.libraryItemId() != null) {
            return agriLibraryPort.findByIdAndUserId(item.libraryItemId(), usuarioId);
        }
        return agriLibraryPort.findByNameAndUserId(item.name(), usuarioId);
    }
}
