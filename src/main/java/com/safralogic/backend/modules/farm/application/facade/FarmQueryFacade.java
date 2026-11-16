package com.safralogic.backend.modules.farm.application.facade;

import java.util.List;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.farm.application.service.FindFarmService;
import com.safralogic.backend.modules.farm.application.service.FindFarmsByUserIdService;
import com.safralogic.backend.modules.farm.application.service.ListFarmService;
import com.safralogic.backend.modules.farm.application.service.SearchFarmByNameService;
import com.safralogic.backend.modules.farm.domain.dto.response.FarmResponseDetails;
import com.safralogic.backend.modules.farm.domain.entity.Farm;

import lombok.RequiredArgsConstructor;

/**
 * Consultas de fazenda para quem lê de fora do módulo (hoje, o assistente). Só lê: a gravação fica na
 * {@link FarmModuleFacade}. Cada cliente recebe só o papel que usa ({@link FarmNameLookup}, {@link FarmReader},
 * {@link FarmDetailsLister}); a fachada compõe os três sobre os services que já existem.
 */
@Component
@RequiredArgsConstructor
public class FarmQueryFacade implements FarmNameLookup, FarmReader, FarmDetailsLister {

    private final SearchFarmByNameService searchFarmByNameService;
    private final FindFarmsByUserIdService findFarmsByUserIdService;
    private final ListFarmService listFarmService;
    private final FindFarmService findFarmService;

    @Override
    public List<Farm> searchFarmsByName(String name, String userId) {
        return searchFarmByNameService.execute(name, userId);
    }

    @Override
    public List<Farm> listFarms(String userId, int max) {
        return listFarmService.execute(null, userId, PageRequest.of(0, max)).getContent();
    }

    @Override
    public Farm findFarmById(Long id, String userId) {
        return findFarmService.execute(id, userId);
    }

    @Override
    public List<FarmResponseDetails> listFarmDetails(String userId) {
        return findFarmsByUserIdService.execute(userId);
    }
}
