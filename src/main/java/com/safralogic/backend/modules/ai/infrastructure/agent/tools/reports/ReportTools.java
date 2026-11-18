package com.safralogic.backend.modules.ai.infrastructure.agent.tools.reports;

import java.util.List;
import java.util.stream.Collectors;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;
import com.safralogic.backend.modules.cycle.application.facade.OwnedCycleFinder;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.farm.application.facade.FarmModuleFacade;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.field.application.facade.OwnedFieldFinder;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.operation.application.facade.OperationsByCycleLister;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.visit.application.facade.VisitsByCycleLister;
import com.safralogic.backend.modules.visit.domain.entity.Visit;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class ReportTools {

    private final FarmModuleFacade farmFacade;
    private final OwnedFieldFinder fieldFinder;
    private final OwnedCycleFinder cycleFinder;
    private final OperationsByCycleLister operationsByCycle;
    private final VisitsByCycleLister visitsByCycle;

    @Tool(description = "Busca detalhes básicos da fazenda, talhões e ciclo para compor o cabeçalho do relatório.")
    public String getBaseContext(
            @ToolParam(description = "ID da fazenda") Long farmId,
            @ToolParam(description = "Lista de IDs dos talhões") List<Long> fieldIds,
            @ToolParam(description = "ID do ciclo/safra") Long cycleId,
            ToolContext toolContext) {
        String userId = ExtractUtils.requireUserId(toolContext);

        Farm farm = farmFacade.findFarmById(farmId, userId);
        Cycle cycle = cycleFinder.findById(cycleId, userId);
        List<Field> fields = fieldIds.stream()
                .map(id -> fieldFinder.findFieldById(id, userId))
                .collect(Collectors.toList());

        StringBuilder sb = new StringBuilder();
        sb.append("Fazenda: ").append(farm.getName()).append(" (").append(farm.getCity()).append("/")
                .append(farm.getState()).append(")\n");
        sb.append("Ciclo: ").append(cycle.getName()).append(" [Cultura: ").append(cycle.getCulture()).append("]\n");
        sb.append("Talhões: ").append(fields.stream().map(Field::getIdentification).collect(Collectors.joining(", ")));

        return sb.toString();
    }

    @Tool(description = "Busca o histórico de operações agrícolas realizadas no ciclo atual para os talhões selecionados.")
    public List<Operation> getOperationLogs(
            @ToolParam(description = "ID do ciclo/safra") Long cycleId,
            ToolContext toolContext) {
        String userId = ExtractUtils.requireUserId(toolContext);
        // SEC-04: a posse do ciclo é conferida antes de listar (404 para ciclo alheio).
        cycleFinder.findById(cycleId, userId);
        // Busca as primeiras 50 operações para não sobrecarregar o contexto
        return operationsByCycle.listByCycle(cycleId, PageRequest.of(0, 50), userId).getContent();
    }

    @Tool(description = "Busca o histórico de visitas técnicas (diagnósticos e fotos) realizadas no ciclo atual.")
    public List<Visit> getVisitLogs(
            @ToolParam(description = "ID do ciclo/safra") Long cycleId,
            ToolContext toolContext) {
        String userId = ExtractUtils.requireUserId(toolContext);
        // SEC-02: a posse do ciclo é conferida; o userId vem do contexto do servidor (SEC-04).
        return visitsByCycle.listByCycle(cycleId, PageRequest.of(0, 50), userId).getContent();
    }
}
