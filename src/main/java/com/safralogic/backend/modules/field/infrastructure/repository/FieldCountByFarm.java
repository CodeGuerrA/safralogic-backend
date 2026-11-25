package com.safralogic.backend.modules.field.infrastructure.repository;

/** Linha da contagem agrupada de talhões ativos por fazenda (resultado da consulta do {@link FieldRepository}). */
public record FieldCountByFarm(Long farmId, Long total) {
}
