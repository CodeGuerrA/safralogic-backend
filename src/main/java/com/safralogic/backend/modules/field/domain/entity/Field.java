package com.safralogic.backend.modules.field.domain.entity;

import static com.safralogic.backend.shared.util.BrazilDateTime.nowDateTime;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;


import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * ENTIDADE DE DOMÍNIO: Representa um Talhão (Field) de uma Fazenda.
 * Objeto puro (POJO), sem anotações de infraestrutura ou frameworks.
 */
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Field {

    private Long id;
    private Long farmId;
    private String identification;
    private BigDecimal area;
    private String currentCrop; // Opcional
    private String soilType;

    /** Ponto do talhão (WGS 84), marcado pelo técnico no mapa; nulo nos talhões ainda não localizados. */
    private Double latitude;
    private Double longitude;

    @Builder.Default
    private boolean active = true;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime deactivatedAt;

    /** Quem criou o talhão (sub do token); nulo nos antigos. Dono da chave de idempotência. */
    private String createdBy;

    /** Identificador de envio do app offline (idempotência da criação); nulo no web. */
    private UUID clientRequestId;

    public boolean isFromFarm(Long farmId) {
        return this.farmId != null && this.farmId.equals(farmId);
    }

    public void update(String identification, BigDecimal area, String currentCrop, String soilType) {
        if (area != null && area.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Área não pode ser negativa");
        }
        this.identification = identification;
        this.area = area;
        this.currentCrop = currentCrop;
        this.soilType = soilType;
        this.updatedAt = nowDateTime();
    }

    /**
     * Grava o ponto do talhão. O invariante vale em qualquer caminho de entrada: as duas coordenadas
     * juntas e dentro da faixa do WGS 84.
     */
    public void updateLocation(Double latitude, Double longitude) {
        if (latitude == null || longitude == null) {
            throw new IllegalArgumentException("Latitude e longitude devem ser informadas juntas.");
        }
        if (!(latitude >= -90 && latitude <= 90)) {
            throw new IllegalArgumentException("Latitude deve estar entre -90 e 90 graus.");
        }
        if (!(longitude >= -180 && longitude <= 180)) {
            throw new IllegalArgumentException("Longitude deve estar entre -180 e 180 graus.");
        }
        this.latitude = latitude;
        this.longitude = longitude;
        this.updatedAt = nowDateTime();
    }

    public boolean hasLocation() {
        return latitude != null && longitude != null;
    }

    public void deactivate() {
        this.active = false;
        this.deactivatedAt = nowDateTime();
    }
}
