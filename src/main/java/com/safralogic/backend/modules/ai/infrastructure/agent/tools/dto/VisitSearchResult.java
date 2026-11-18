package com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto;

import java.util.List;

/** Resposta da busca de visitas: as visitas ou, quando o talhão não foi identificado, o aviso do que fazer. */
public record VisitSearchResult(String note, List<VisitToolResult> visits) {

    public static VisitSearchResult of(List<VisitToolResult> visits) {
        return new VisitSearchResult(null, visits);
    }

    public static VisitSearchResult note(String note) {
        return new VisitSearchResult(note, List.of());
    }
}
