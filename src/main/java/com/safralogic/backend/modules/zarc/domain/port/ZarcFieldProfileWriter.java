package com.safralogic.backend.modules.zarc.domain.port;

import com.safralogic.backend.modules.zarc.domain.model.ZarcFieldProfile;

/** Papel de quem grava o perfil ZARC do talhão. A posse do talhão se confere antes. */
public interface ZarcFieldProfileWriter {

    /** Grava ou troca o perfil do talhão: o mesmo perfil gravado duas vezes deixa o mesmo estado. */
    void save(Long fieldId, ZarcFieldProfile profile, String userId);
}
