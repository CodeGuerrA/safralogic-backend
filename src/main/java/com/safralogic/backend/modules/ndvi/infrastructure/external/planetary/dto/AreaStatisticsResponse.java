package com.safralogic.backend.modules.ndvi.infrastructure.external.planetary.dto;

import java.util.Map;

/**
 * Resposta de {@code POST /item/statistics} (titiler, Feature GeoJSON): as estatísticas vêm em
 * {@code properties.statistics}, chaveadas pelo texto de cada expressão pedida. Só a soma e a contagem de
 * pixels com dado são usadas; o resto da resposta é ignorado.
 */
public record AreaStatisticsResponse(Properties properties) {

    public record Properties(Map<String, Statistic> statistics) {
    }

    public record Statistic(Double sum, Double count) {
    }
}
