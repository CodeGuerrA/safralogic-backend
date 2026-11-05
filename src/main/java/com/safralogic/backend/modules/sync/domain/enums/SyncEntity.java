package com.safralogic.backend.modules.sync.domain.enums;

import java.util.Arrays;
import java.util.Optional;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Entidades que o aplicativo baixa, na ordem de pai para filho: o app chama uma por uma nesta ordem,
 * e uma queda no meio retoma na entidade em que parou. O nome do caminho é o que aparece na URL.
 */
@Getter
@RequiredArgsConstructor
public enum SyncEntity {

    LIBRARY("library"),
    PRODUCER("producers"),
    FARM("farms"),
    FIELD("fields"),
    CYCLE("cycles"),
    OPERATION("operations"),
    VISIT("visits"),
    SOIL_ANALYSIS("soil-analyses"),
    SOIL_ANALYSIS_LAYER("soil-analysis-layers"),
    SOIL_CALCULATION("soil-calculations"),
    REPORT("reports");

    private final String path;

    /** Allowlist: só os nomes acima casam; qualquer outro texto do cliente vira vazio. */
    public static Optional<SyncEntity> fromPath(String path) {
        return Arrays.stream(values()).filter(e -> e.path.equals(path)).findFirst();
    }
}
