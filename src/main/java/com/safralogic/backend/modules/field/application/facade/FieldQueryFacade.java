package com.safralogic.backend.modules.field.application.facade;

import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.field.application.service.FindFieldByFarmNameService;
import com.safralogic.backend.modules.field.application.service.FindFieldService;
import com.safralogic.backend.modules.field.application.service.ListFieldService;
import com.safralogic.backend.modules.field.domain.dto.FieldSummary;
import com.safralogic.backend.modules.field.domain.dto.response.FieldResponseDetails;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.port.FieldIdSearchPort;

import lombok.RequiredArgsConstructor;

/**
 * Consultas de talhão para quem lê de fora do módulo (o assistente e o ZARC). Só lê: a gravação fica na
 * {@link FieldModuleFacade}. Cada cliente recebe só o papel que usa ({@link FieldLister},
 * {@link FieldDetailsLister}, {@link FieldIdSearch}, {@link FieldReader}); a fachada compõe os papéis sobre os services e
 * a porta de busca.
 */
@Component
@RequiredArgsConstructor
public class FieldQueryFacade implements FieldLister, FieldDetailsLister, FieldIdSearch, FieldReader,
        FieldIdentificationReader {

    private final FindFieldByFarmNameService findFieldByFarmNameService;
    private final ListFieldService listFieldService;
    private final FieldIdSearchPort fieldIdSearchPort;
    private final FindFieldService findFieldService;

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

    @Override
    public FieldSummary findFieldById(Long id, String userId) {
        Field field = findFieldService.execute(id, userId);
        return new FieldSummary(field.getId(), field.getFarmId(), field.getCurrentCrop());
    }

    @Override
    public String findFieldIdentification(Long id, String userId) {
        return findFieldService.execute(id, userId).getIdentification();
    }
}
