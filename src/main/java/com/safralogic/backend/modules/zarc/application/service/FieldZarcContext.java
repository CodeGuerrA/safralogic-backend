package com.safralogic.backend.modules.zarc.application.service;

import java.util.Optional;

import com.safralogic.backend.modules.field.domain.dto.FieldSummary;
import com.safralogic.backend.modules.zarc.domain.model.ZarcFieldProfile;

/** O que se sabe do talhão antes de montar a janela: o talhão (já conferido como do usuário) e o perfil salvo, se houver. */
public record FieldZarcContext(FieldSummary field, Optional<ZarcFieldProfile> savedProfile) {
}
