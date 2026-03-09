package com.safralogic.backend.modules.agrilibrary.domain.entity;

import java.time.LocalDateTime;

import com.safralogic.backend.modules.agrilibrary.domain.enums.AgriculturalLibraryType;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * DOMAIN ENTITY: Classe pura de domínio que representa a Biblioteca Agrícola.
 * Zero dependências de framework, exceto Lombok.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class AgriculturalLibrary {
    private Long id;
    private String name;
    private AgriculturalLibraryType type;
    private String userId;
    private boolean active = true;
    private LocalDateTime deactivatedAt;

    public void deactivate() {
        this.active = false;
        this.deactivatedAt = LocalDateTime.now();
    }
}
