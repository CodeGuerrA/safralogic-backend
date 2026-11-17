package com.safralogic.backend.modules.reports.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.farm.application.facade.FarmReader;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.field.application.facade.FieldIdentificationReader;
import com.safralogic.backend.modules.producer.application.facade.ProducerReader;
import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.reports.domain.entity.Report;

import lombok.RequiredArgsConstructor;

/**
 * Quem aparece no relatório: a fazenda, o talhão (se houver) e o produtor dono, sempre pelo usuário. Um elo
 * que não é dele é 404 na fachada do módulo dono.
 */
@Service
@RequiredArgsConstructor
public class ReportPartiesLoader {

    private final FarmReader farmReader;
    private final FieldIdentificationReader fieldIdentificationReader;
    private final ProducerReader producerReader;

    /** A fazenda do pedido, lida pelo usuário. */
    public Farm loadFarm(Long farmId, String userId) {
        return farmReader.findFarmById(farmId, userId);
    }

    /** O produtor dono da fazenda; fazenda sem produtor vinculado não tem o que mostrar. */
    public Producer loadProducerOf(Farm farm, String userId) {
        return farm.getProducerId() == null ? null : producerReader.findProducerById(farm.getProducerId(), userId);
    }

    /**
     * Os nomes que o relatório cita, da fazenda, do talhão (se houver) e do produtor dono, sempre pelo usuário:
     * um elo que não é dele é 404 na fachada do módulo dono.
     */
    public ReportParties loadParties(Report report, String userId) {
        Farm farm = loadFarm(report.getFarmId(), userId);
        // Sem talhão (relatório da fazenda) não há o que mostrar: a linha some, sem traço no lugar.
        String fieldName = report.getFieldId() == null ? null
                : fieldIdentificationReader.findFieldIdentification(report.getFieldId(), userId);
        Producer producer = producerReader.findProducerById(farm.getProducerId(), userId);
        return new ReportParties(farm.getName(), fieldName, producer.getId(), producer.getName(),
                producer.getEmail());
    }
}
