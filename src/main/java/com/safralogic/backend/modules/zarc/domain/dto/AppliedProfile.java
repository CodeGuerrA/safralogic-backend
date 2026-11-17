package com.safralogic.backend.modules.zarc.domain.dto;

import com.safralogic.backend.modules.zarc.domain.model.PlantingManagement;
import com.safralogic.backend.modules.zarc.domain.model.SoilGroup;

/**
 * O perfil aplicado à janela; {@code saved} é falso quando o técnico ainda não salvou perfil (valem os padrões).
 * {@code soilGroup} é o grupo de solo salvo no talhão, nulo sem ele.
 */
public record AppliedProfile(PlantingManagement management, Integer managementLevel, SoilGroup soilGroup,
        boolean saved) {

    public AppliedProfile(PlantingManagement management, Integer managementLevel, boolean saved) {
        this(management, managementLevel, null, saved);
    }
}
