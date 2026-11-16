package com.safralogic.backend.modules.farm.application.facade;

import java.util.List;

import com.safralogic.backend.modules.farm.domain.entity.Farm;

/** Papel de quem acha a fazenda do usuário pelo nome digitado (hoje, o assistente). */
public interface FarmNameLookup {

    /** As fazendas do usuário cujo nome contém o texto (parcial, sem diferenciar maiúsculas); vazio se nenhuma. */
    List<Farm> searchFarmsByName(String name, String userId);

    /** Até {@code max} fazendas do usuário, para oferecer como escolha quando o nome não bate com nenhuma. */
    List<Farm> listFarms(String userId, int max);
}
