package com.safralogic.backend.modules.agrilibrary.domain.entity;

import static com.safralogic.backend.shared.util.BrazilDateTime.nowDateTime;

import java.time.LocalDateTime;
import java.util.UUID;

import com.safralogic.backend.modules.agrilibrary.domain.enums.AgriculturalLibraryType;

import lombok.*;

/**
 * DOMAIN ENTITY: Classe pura de domínio que representa a Biblioteca Agrícola.
 * Zero dependências de framework, exceto Lombok.
 */
@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode(of = "id")
public class AgriculturalLibrary {
    private Long id;
    private String name;
    private AgriculturalLibraryType type;
    private String userId;
    private boolean active = true;
    private LocalDateTime deactivatedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    /** Identificador de envio do app offline (idempotência da criação, por usuário); nulo no web. */
    private UUID clientRequestId;

    public AgriculturalLibrary(Long id, String name, AgriculturalLibraryType type, String userId, boolean active,
            LocalDateTime deactivatedAt) {
        this.id = id;
        this.name = name;
        this.type = type;
        this.userId = userId;
        this.active = active;
        this.deactivatedAt = deactivatedAt;
    }

    public void update(String name, AgriculturalLibraryType type) {
        this.name = name;
        this.type = type;
    }

    public void deactivate() {
        this.active = false;
        this.deactivatedAt = nowDateTime();
    }
}
