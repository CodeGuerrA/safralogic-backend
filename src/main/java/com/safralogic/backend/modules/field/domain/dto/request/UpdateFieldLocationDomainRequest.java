package com.safralogic.backend.modules.field.domain.dto.request;

/** DOMAIN DTO: dados para gravar o ponto de um talhão. Java puro. */
public record UpdateFieldLocationDomainRequest(Long id, Double latitude, Double longitude, String userId) {
}
