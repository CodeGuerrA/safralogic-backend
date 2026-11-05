package com.safralogic.backend.modules.agrilibrary.domain.entity;

import static com.safralogic.backend.shared.util.BrazilDateTime.nowDateTime;

import java.time.LocalDateTime;

import com.safralogic.backend.modules.agrilibrary.domain.enums.AgriculturalLibraryType;

import lombok.*;

/**
 * DOMAIN ENTITY: Classe pura de domínio que representa a Biblioteca Agrícola.
 * Zero dependências de framework, exceto Lombok.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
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

    /** Construtor sem as datas de gravação, que só a persistência preenche. */
    public AgriculturalLibrary(Long id, String name, AgriculturalLibraryType type, String userId, boolean active,
            LocalDateTime deactivatedAt) {
        this(id, name, type, userId, active, deactivatedAt, null, null);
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
