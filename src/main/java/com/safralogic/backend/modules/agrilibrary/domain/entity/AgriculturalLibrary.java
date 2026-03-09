package com.safralogic.backend.modules.agrilibrary.domain.entity;

import com.safralogic.backend.modules.agrilibrary.domain.enums.AgriculturalLibraryType;

import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

/**
 * DOMAIN ENTITY: Classe pura de domínio que representa a Biblioteca Agrícola.
 * Zero dependências de framework, exceto Lombok.
 */
@Getter
@Setter
@Builder
public class AgriculturalLibrary {
    private Long id;
    private String name;
    private AgriculturalLibraryType type;
    private String userId;

    @Builder.Default
    private boolean active = true;

    public void deactivate() {
        this.active = false;
    }
}
