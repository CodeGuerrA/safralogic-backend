package com.safralogic.backend.modules.zarc.application.facade;

import com.safralogic.backend.modules.zarc.domain.model.ZarcFieldProfile;

/** Papel de quem grava o perfil ZARC do talhão (hoje, o controlador da tela); confere o dono do talhão (404). */
public interface FieldProfileWriter {

    /** Idempotente: repetir o mesmo perfil deixa o mesmo estado. Devolve o perfil gravado. */
    ZarcFieldProfile saveProfile(Long fieldId, String userId, ZarcFieldProfile profile);
}
