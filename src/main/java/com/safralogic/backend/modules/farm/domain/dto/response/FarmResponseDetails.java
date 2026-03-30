package com.safralogic.backend.modules.farm.domain.dto.response;

public record FarmResponseDetails(
        String name,
        String city,
        String state,
        String userId,
        Integer fieldCount) {
}
