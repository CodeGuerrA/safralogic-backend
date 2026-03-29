package com.safralogic.backend.modules.ai.infrastructure.tools.dto;

public record FarmCreationRequest(
        String farmName,
        String city,
        String state,
        String producerName,
        String userId) {

}
