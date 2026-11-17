package com.safralogic.backend.modules.reports.application.service;

import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.reports.domain.dto.GenerateReportDomainRequest;
import com.safralogic.backend.modules.reports.domain.entity.Report;

import lombok.RequiredArgsConstructor;

/**
 * A entrada única do que o PDF imprime: junta quem aparece no relatório ({@link ReportPartiesLoader}) com o
 * trabalho de campo ({@link ReportFieldWorkLoader}). Só lê e confere posse: o desenho do documento é do
 * ReportPdfBuilder.
 */
@Service
@RequiredArgsConstructor
public class ReportDataLoader {

    private final ReportPartiesLoader partiesLoader;
    private final ReportFieldWorkLoader fieldWorkLoader;

    public ReportData load(GenerateReportDomainRequest request, String userId) {
        Farm farm = partiesLoader.loadFarm(request.getFarmId(), userId);
        Producer producer = partiesLoader.loadProducerOf(farm, userId);
        return fieldWorkLoader.load(request, userId, farm, producer);
    }

    /**
     * Os nomes que o relatório cita, da fazenda, do talhão (se houver) e do produtor dono, sempre pelo usuário:
     * um elo que não é dele é 404 na fachada do módulo dono.
     */
    public ReportParties loadParties(Report report, String userId) {
        return partiesLoader.loadParties(report, userId);
    }

    /** Os talhões pedidos que são da fazenda do usuário. */
    List<Field> ownedRequestedFields(GenerateReportDomainRequest request, String userId) {
        return fieldWorkLoader.ownedRequestedFields(request, userId);
    }

    /** A safra pedida, só depois de confirmada como de um talhão do usuário (falha fechada). */
    Cycle loadOwnedCycle(Long cycleId, String userId, Set<Long> ownedFieldIds) {
        return fieldWorkLoader.loadOwnedCycle(cycleId, userId, ownedFieldIds);
    }
}
