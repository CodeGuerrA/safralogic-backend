package com.safralogic.backend.modules.operation.application.facade;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.safralogic.backend.modules.operation.domain.dto.request.CreateOperationDomainRequest;
import com.safralogic.backend.modules.operation.domain.dto.request.UpdateOperationDomainRequest;
import com.safralogic.backend.modules.operation.domain.dto.response.CreateOperationResult;
import com.safralogic.backend.modules.operation.domain.dto.response.OperationResponseDetails;
import com.safralogic.backend.modules.operation.domain.dto.response.OperationAIPendingResponse;
import com.safralogic.backend.modules.operation.domain.dto.response.PendingOperationSummary;
import com.safralogic.backend.modules.operation.domain.entity.Operation;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.time.LocalTime;

public interface OperationModuleFacade {

    CreateOperationResult createOperation(CreateOperationDomainRequest request);

    Operation findOperationById(Long id, String userId);

    /**
     * Como {@link #findOperationById}, travando a operação até o fim da transação: quem muda algo que depende do
     * status dela (os insumos) espera a finalização ou a reabertura em curso. Chamar dentro de uma transação.
     */
    Operation findOperationByIdForUpdate(Long id, String userId);

    Page<Operation> listOperationsByField(Long fieldId, String userId, Pageable pageable);
    Page<Operation> listByCycle(Long cycleId, Pageable pageable, String userId);

    /** Operações do ciclo sem custo, da mais recente à mais antiga; o ciclo tem de ser do usuário. */
    Page<Operation> listWithoutCostByCycle(Long cycleId, Pageable pageable, String userId);

    Operation updateOperation(UpdateOperationDomainRequest request);

    /**
     * Corrige só o custo (null = sem custo), em operação pendente ou finalizada e sem reabri-la. Recusa com 422 se a
     * safra já foi encerrada.
     */
    Operation updateCost(Long id, BigDecimal cost, String userId);

    /**
     * Finaliza a operação guardando o relato do que foi feito. Relato {@code null} é o cliente antigo (o app do
     * celular, que ainda não manda o relato): finaliza sem relato. Relato só de espaços é recusado.
     */
    Operation finalizeOperation(Long id, String userId, String completionNotes);

    /** Volta uma operação finalizada para pendente, para ser corrigida. */
    Operation reopenOperation(Long id, String userId);

    /** Altera apenas data e hora, preservando o resto da operação. */
    Operation rescheduleOperation(Long id, String userId, LocalDate newDate, LocalTime newTime);

    void deleteOperation(Long id, String userId);

    /** Restaura uma operação excluída; a posse é checada na própria consulta. */
    Operation restoreOperation(Long id, String userId);

    /** Operações do talhão pelo nome (busca do assistente); só do usuário. */
    List<OperationResponseDetails> listByFieldName(String fieldName, String userId);

    /** Operações pendentes do talhão pelo nome, com o id que o assistente usa para reagendar. */
    List<OperationAIPendingResponse> listPendingByFieldName(String fieldName, String userId);

    /** Agenda: todas as operações agendadas do usuário, em todos os talhões dele. */
    List<OperationResponseDetails> listScheduled(String userId);

    /** Rotina do sistema (alertas): pendentes de todos os usuários com data na janela, inclusive as pontas. */
    List<PendingOperationSummary> listPendingBetween(LocalDate from, LocalDate until);

    /** Alertas, na leitura: pendentes de um usuário com data na janela, inclusive as pontas. */
    List<PendingOperationSummary> listPendingBetween(String userId, LocalDate from, LocalDate until);

    /** Rotina do sistema (alertas): dentre os ids, os que continuam pendentes. */
    List<PendingOperationSummary> listPendingByIds(Collection<Long> operationIds);
}
