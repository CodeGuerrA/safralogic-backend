package com.safralogic.backend.modules.zarc.domain.port;

import java.util.Optional;

import com.safralogic.backend.modules.zarc.domain.model.ZarcFieldProfile;

/** Papel de quem só lê o perfil ZARC do talhão (manejo e nível de manejo). A posse do talhão se confere antes. */
public interface ZarcFieldProfileReader {

    Optional<ZarcFieldProfile> findByFieldId(Long fieldId);
}
