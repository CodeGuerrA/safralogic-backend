package com.safralogic.backend.modules.soilanalysis.application.service;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.farm.application.facade.FarmReader;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.field.application.facade.FieldReader;
import com.safralogic.backend.modules.field.domain.dto.FieldSummary;
import com.safralogic.backend.modules.producer.application.facade.ProducerReader;
import com.safralogic.backend.modules.soilanalysis.domain.model.PersonalDataTerms;

import lombok.RequiredArgsConstructor;

/**
 * Os nomes que o sistema já conhece para o laudo de um talhão: o produtor dono e a fazenda. Saem das fachadas dos
 * módulos donos, sempre pelo usuário (o mesmo caminho do relatório, ReportPartiesLoader); um elo que não é dele é
 * 404 lá. Falha aqui não é engolida: sem os nomes não há como cobri-los, e o laudo não deve sair.
 */
@Service
@RequiredArgsConstructor
public class SoilReportPersonalTermsLoader {

    private final FieldReader fieldReader;
    private final FarmReader farmReader;
    private final ProducerReader producerReader;

    /** @param fieldId nulo (anexo do chat sem talhão) procura só os padrões: CPF, CNPJ, e-mail e telefone */
    public PersonalDataTerms load(Long fieldId, String userId) {
        if (fieldId == null) {
            return PersonalDataTerms.none();
        }
        FieldSummary field = fieldReader.findFieldById(fieldId, userId);
        Farm farm = farmReader.findFarmById(field.farmId(), userId);
        List<String> people = new ArrayList<>();
        if (farm.getProducerId() != null) {
            people.add(producerReader.findProducerById(farm.getProducerId(), userId).getName());
        }
        return PersonalDataTerms.of(people, List.of(farm.getName()));
    }
}
