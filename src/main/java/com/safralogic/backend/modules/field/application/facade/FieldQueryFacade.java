package com.safralogic.backend.modules.field.application.facade;

import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.field.application.service.FindFieldByFarmNameService;
import com.safralogic.backend.modules.field.application.service.ListFieldService;
import com.safralogic.backend.modules.field.domain.dto.response.FieldResponseDetails;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.port.FieldIdSearchPort;

import lombok.RequiredArgsConstructor;

/**
 * Consultas de talhão para quem lê de fora do módulo (hoje, o assistente). Só lê: a gravação fica na
 * {@link FieldModuleFacade}. Cada cliente recebe só o papel que usa ({@link FieldLister},
 * {@link FieldDetailsLister}, {@link FieldIdSearch}); a fachada compõe os papéis sobre os services e a porta de busca.
 */
@Component
@RequiredArgsConstructor
public class FieldQueryFacade implements FieldLister, FieldDetailsLister, FieldIdSearch {

    private final FindFieldByFarmNameService findFieldByFarmNameService;
    private final ListFieldService listFieldService;
    private final FieldIdSearchPort fieldIdSearchPort;

    @Override
    public List<Field> listFields(String userId) {
        return listFieldService.execute(null, userId, Pageable.unpaged()).getContent();
    }

    @Override
    public List<FieldResponseDetails> listFieldDetailsByFarmName(String farmName, String userId) {
        return findFieldByFarmNameService.execute(farmName, userId);
    }

    @Override
    public List<Long> findOwnedIdsByIdentification(String userId, String term) {
        return fieldIdSearchPort.findIdsByOwnerAndIdentification(userId, term);
    }
}
