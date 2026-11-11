package com.safralogic.backend.modules.reports.application.service;

import java.util.HashSet;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.farm.application.facade.FarmModuleFacade;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.reports.domain.dto.GenerateReportDomainRequest;

import lombok.RequiredArgsConstructor;

/**
 * Confere, na hora do pedido, o que a geração em segundo plano vai ler: a fazenda é do usuário, cada
 * talhão pedido é dessa fazenda e o ciclo é de um desses talhões. Sem isto, um pedido com id alheio
 * voltaria 202 e só depois viraria FAILED, em vez do 404/400 imediato de sempre.
 *
 * <p>Mais estrita que a montagem: um talhão pedido que não é da fazenda recusa o pedido inteiro. A tela
 * só oferece os talhões do próprio usuário, então só um pedido forjado cai aqui.
 */
@Service
@RequiredArgsConstructor
public class ReportAccessChecker {

    private final FarmModuleFacade farmFacade;
    private final ReportDataLoader dataLoader;

    public void check(GenerateReportDomainRequest request, String userId) {
        BuildReportPdfService.requireCycleForAi(request);
        farmFacade.findFarmById(request.getFarmId(), userId);
        List<Field> fields = dataLoader.ownedRequestedFields(request, userId);
        if (fields.size() != new HashSet<>(request.getFieldIds()).size()) {
            throw new IllegalArgumentException("Talhão informado não pertence à fazenda.");
        }
        dataLoader.loadOwnedCycle(request.getCycleId(), userId,
                fields.stream().map(Field::getId).collect(Collectors.toSet()));
    }
}
