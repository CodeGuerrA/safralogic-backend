package com.safralogic.backend.modules.agrocalculator.domain.enums;

/**
 * Extrator do P ou do K como o laudo diz (EXT-07), do lado da calculadora: o módulo do laudo
 * tem o seu enum, e este domínio não o importa. OTHER é o extrator dito e fora da lista;
 * UNKNOWN, o laudo que não diz (e a camada lida antes da EXT-07).
 */
public enum ReportedExtractor {
    RESIN,
    MEHLICH_1,
    MEHLICH_3,
    BRAY_1,
    OTHER,
    UNKNOWN
}
