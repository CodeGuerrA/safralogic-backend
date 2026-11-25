package com.safralogic.backend.modules.field.domain.port;

import java.util.List;

import com.safralogic.backend.modules.field.domain.dto.response.FieldContext;

/** Papel de quem busca talhões do usuário pelo nome (a identificação), com fazenda, produtor e dono (a busca da operação por talhão). */
public interface FieldContextByNameReader {

    /** Os talhões ativos do usuário cuja identificação contém o texto (parcial, sem diferenciar maiúsculas). */
    List<FieldContext> findContextsByOwnerAndIdentification(String userId, String identification);
}
