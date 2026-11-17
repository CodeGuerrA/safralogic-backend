package com.safralogic.backend.modules.zarc.domain.dto;

import com.safralogic.backend.modules.zarc.domain.model.PlantingManagement;

/** O perfil aplicado à janela; {@code saved} é falso quando o técnico ainda não salvou perfil (valem os padrões). */
public record AppliedProfile(PlantingManagement management, Integer managementLevel, boolean saved) {
}
