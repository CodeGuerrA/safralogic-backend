package com.safralogic.backend.modules.operation.infrastructure.adapter;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;

import org.springframework.dao.DataAccessException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.operation.application.exception.OperationBusinessException;
import com.safralogic.backend.modules.operation.domain.dto.response.OperationAIPendingResponse;
import com.safralogic.backend.modules.operation.domain.dto.response.OperationResponseDetails;
import com.safralogic.backend.modules.operation.domain.dto.response.OperationSummary;
import com.safralogic.backend.modules.operation.domain.dto.response.PendingOperationSummary;
import com.safralogic.backend.modules.operation.infrastructure.repository.entity.OperationJpaEntity;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;
import com.safralogic.backend.modules.operation.domain.model.ZarcPlantingProof;
import com.safralogic.backend.modules.operation.domain.enums.OperationErrorCode;
import com.safralogic.backend.modules.operation.domain.enums.OperationStatus;
import com.safralogic.backend.modules.operation.domain.port.OperationFindPort;
import com.safralogic.backend.modules.operation.domain.port.OperationByCycleListPort;
import com.safralogic.backend.modules.operation.domain.port.OperationByUserListPort;
import com.safralogic.backend.modules.operation.domain.port.OperationFieldDetailsListPort;
import com.safralogic.backend.modules.operation.domain.port.OperationSummaryListPort;
import com.safralogic.backend.modules.operation.domain.port.OperationWithoutCostListPort;
import com.safralogic.backend.modules.operation.domain.port.PendingOperationSummaryListPort;
import com.safralogic.backend.modules.operation.domain.port.ScheduledOperationListPort;
import com.safralogic.backend.modules.operation.infrastructure.repository.OperationRepository;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationAIMapper;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationDetailsMapper;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationPersistenceMapper;
import com.safralogic.backend.shared.pagination.PageQuery;
import com.safralogic.backend.shared.pagination.PageResult;
import com.safralogic.backend.shared.pagination.SpringPages;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * ADAPTER DE LEITURA: Responsável por consultar operações no banco.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OperationQueryAdapter implements OperationFindPort, OperationByUserListPort, OperationByCycleListPort,
        OperationWithoutCostListPort, OperationFieldDetailsListPort, ScheduledOperationListPort,
        PendingOperationSummaryListPort, OperationSummaryListPort {

    private static final int IN_BATCH = 1000;

    private final OperationRepository repository;
    private final OperationPersistenceMapper mapper;
    private final EntityManager entityManager;
    private final OperationDetailsMapper detailsMapper;
    private final OperationAIMapper aiMapper;

    @Override
    @Transactional(readOnly = true)
    public Optional<Operation> findById(Long id) {
        log.debug("Buscando operacao por id na base de dados: id={}", id);
        try {
            return repository.findById(id).map(mapper::toDomain);
        } catch (DataAccessException e) {
            log.error("Erro na busca de operacao: id={}, erro={}", id, e.getMessage(), e);
            throw new OperationBusinessException(OperationErrorCode.OPERATION_READ_FAILED, "Erro ao buscar operacao",
                    id, e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Operation> findByCreatorAndClientRequestId(String createdBy, UUID clientRequestId) {
        try {
            return repository.findByCreatedByAndClientRequestId(createdBy, clientRequestId).map(mapper::toDomain);
        } catch (DataAccessException e) {
            log.error("Erro na busca de operacao por clientRequestId: erro={}", e.getMessage(), e);
            throw new OperationBusinessException(OperationErrorCode.OPERATION_READ_FAILED,
                    "Erro ao buscar operacao por identificador de envio", null, e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Operation> findByIdAndUserId(Long id, String userId) {
        log.debug("Buscando operacao por id e dono na base de dados: id={}, userId={}", id, userId);
        try {
            return repository.findByIdAndUserId(id, userId).map(mapper::toDomain);
        } catch (DataAccessException e) {
            log.error("Erro na busca de operacao: id={}, userId={}, erro={}", id, userId, e.getMessage(), e);
            throw new OperationBusinessException(OperationErrorCode.OPERATION_READ_FAILED, "Erro ao buscar operacao",
                    id, e);
        }
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<Operation> findByIdAndUserIdForUpdate(Long id, String userId) {
        log.debug("Buscando operacao com trava por id e dono: id={}, userId={}", id, userId);
        try {
            return repository.lockByIdAndUserId(id, userId)
                    .map(this::reloadLocked)
                    .map(mapper::toDomain);
        } catch (DataAccessException e) {
            log.error("Erro na busca de operacao com trava: id={}, userId={}, erro={}", id, userId, e.getMessage(), e);
            throw new OperationBusinessException(OperationErrorCode.OPERATION_READ_FAILED, "Erro ao buscar operacao",
                    id, e);
        }
    }

    /**
     * Quando a operação já está guardada no EntityManager (era o caso com o OSIV ligado, hoje desligado em
     * application.properties, e é o caso de qualquer leitura anterior na mesma transação), o SELECT ... FOR UPDATE
     * trava a linha, mas o Hibernate devolve a instância guardada sem recarregar o estado (só sobe o modo de trava):
     * a transação leria um estado velho, mesmo com a linha travada. O refresh com trava recarrega o estado atual do
     * banco, logo depois da trava.
     */
    private OperationJpaEntity reloadLocked(OperationJpaEntity locked) {
        entityManager.refresh(locked, LockModeType.PESSIMISTIC_WRITE);
        return locked;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Operation> findByFieldId(Long fieldId) {
        log.debug("Listando operacoes do talhao de forma completa: fieldId={}", fieldId);
        try {
            return repository.findByFieldId(fieldId).stream()
                    .map(mapper::toDomain)
                    .toList();
        } catch (DataAccessException e) {
            log.error("Erro na listagem completa de operacoes por talhao: fieldId={}, erro={}", fieldId, e.getMessage(),
                    e);
            throw new OperationBusinessException(OperationErrorCode.OPERATION_READ_FAILED,
                    "Erro ao buscar operacoes por fieldId", fieldId, e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<Operation> listByUserId(String userId, PageQuery pageQuery) {
        Pageable pageable = SpringPages.toPageable(pageQuery);
        log.debug("Listando operacoes do usuario paginadas: userId={}, page={}", userId, pageable.getPageNumber());
        try {
            return SpringPages.toResult(repository.findAllByUserId(userId, pageable).map(mapper::toDomain));
        } catch (DataAccessException e) {
            log.error("Erro na listagem paginada de operacoes por usuario: userId={}, erro={}", userId, e.getMessage(),
                    e);
            throw new OperationBusinessException(OperationErrorCode.OPERATION_READ_FAILED,
                    "Erro ao listar operacoes do usuario", null, e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<Operation> listByCycleId(Long cycleId, PageQuery pageQuery) {
        Pageable pageable = SpringPages.toPageable(pageQuery);
        log.debug("Listando operacoes do ciclo: cycleId={}", cycleId);
        try {
            return SpringPages.toResult(repository.findByCycleId(cycleId, pageable).map(mapper::toDomain));
        } catch (DataAccessException e) {
            log.error("Erro ao listar operacoes do ciclo: cycleId={}, erro={}", cycleId, e.getMessage(), e);
            throw new OperationBusinessException(OperationErrorCode.OPERATION_READ_FAILED,
                    "Erro ao listar operacoes do ciclo", null, e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<Operation> listWithoutCostByCycleId(Long cycleId, Collection<Long> coveredOperationIds,
            PageQuery pageQuery) {
        // A ordem é a da consulta; o sort do pedido não entra, senão ele se somaria ao ORDER BY fixo.
        Pageable pageable = pageQuery.isUnpaged() ? Pageable.unpaged()
                : PageRequest.of(pageQuery.page(), pageQuery.size());
        log.debug("Listando operacoes sem custo do ciclo: cycleId={}", cycleId);
        try {
            return SpringPages.toResult(repository.findWithoutCostByCycleId(cycleId,
                    // IN () vazio não é portável: o id -1 nunca existe
                    coveredOperationIds == null || coveredOperationIds.isEmpty() ? List.of(-1L) : coveredOperationIds,
                    pageable).map(mapper::toDomain));
        } catch (DataAccessException e) {
            log.error("Erro ao listar operacoes sem custo do ciclo: cycleId={}, erro={}", cycleId, e.getMessage(), e);
            throw new OperationBusinessException(OperationErrorCode.OPERATION_READ_FAILED,
                    "Erro ao listar operacoes sem custo do ciclo", null, e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existsPendingByCycleId(Long cycleId) {
        log.debug("Verificando operacoes pendentes no ciclo: cycleId={}", cycleId);
        return repository.existsByCycleIdAndStatus(cycleId, OperationStatus.PENDING);
    }

    @Override
    @Transactional(readOnly = true)
    public List<OperationResponseDetails> listDetailsByFieldNameAndUserId(String fieldName, String userId) {
        log.debug("Listando detalhes de operacoes por nome de talhao: fieldName={}, userId={}", fieldName, userId);
        try {
            return repository.findAllByFieldNameAndUserId(fieldName, userId)
                    .stream()
                    .map(detailsMapper::toDetails)
                    .toList();
        } catch (DataAccessException e) {
            log.error("Erro ao listar detalhes de operacoes por nome de talhao: fieldName={}, erro={}", fieldName,
                    e.getMessage(), e);
            throw new OperationBusinessException(OperationErrorCode.OPERATION_READ_FAILED,
                    "Erro ao listar detalhes de operacoes por nome de talhao", null, e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<OperationResponseDetails> listScheduledDetailsByUserId(String userId) {
        log.debug("Listando detalhes de operacoes agendadas para usuario: userId={}", userId);
        try {
            return repository.findAllScheduledByUserId(userId, LocalDate.now())
                    .stream()
                    .map(detailsMapper::toDetails)
                    .toList();
        } catch (DataAccessException e) {
            log.error("Erro ao listar detalhes de operacoes agendadas: userId={}, erro={}", userId, e.getMessage(), e);
            throw new OperationBusinessException(OperationErrorCode.OPERATION_READ_FAILED,
                    "Erro ao listar detalhes de operacoes agendadas", null, e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<OperationAIPendingResponse> findPendingByFieldNameAndUserId(String fieldName, String userId) {
        log.debug("Buscando operacoes pendentes por talhao: fieldName={}, userId={}", fieldName, userId);
        try {
            return repository.findPendingByFieldNameAndUserId(fieldName, userId)
                    .stream()
                    .map(aiMapper::toPendingResponse)
                    .toList();
        } catch (DataAccessException e) {
            log.error("Erro ao buscar operacoes pendentes por talhao: fieldName={}, userId={}, erro={}", fieldName,
                    userId, e.getMessage(), e);
            throw new OperationBusinessException(OperationErrorCode.OPERATION_READ_FAILED,
                    "Erro ao buscar operacoes pendentes por talhao", null, e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<PendingOperationSummary> listPendingSummariesBetween(LocalDate from, LocalDate until) {
        try {
            return repository.findPendingBetween(from, until).stream().map(this::toSummary).toList();
        } catch (DataAccessException e) {
            log.error("Erro ao listar operacoes pendentes por janela: erro={}", e.getMessage(), e);
            throw new OperationBusinessException(OperationErrorCode.OPERATION_READ_FAILED,
                    "Erro ao listar operacoes pendentes", null, e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<PendingOperationSummary> listPendingSummariesBetween(String userId, LocalDate from, LocalDate until) {
        try {
            return repository.findPendingBetweenByUserId(userId, from, until).stream().map(this::toSummary).toList();
        } catch (DataAccessException e) {
            log.error("Erro ao listar operacoes pendentes do usuario por janela: erro={}", e.getMessage(), e);
            throw new OperationBusinessException(OperationErrorCode.OPERATION_READ_FAILED,
                    "Erro ao listar operacoes pendentes", null, e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<PendingOperationSummary> listPendingSummariesByIds(Collection<Long> operationIds) {
        if (operationIds.isEmpty()) {
            return List.of();
        }
        try {
            // IN em lotes de 1000: a reconciliação diária confere todos os alertas de atraso abertos.
            List<Long> ids = List.copyOf(operationIds);
            List<PendingOperationSummary> result = new ArrayList<>();
            for (int from = 0; from < ids.size(); from += IN_BATCH) {
                repository.findPendingByIds(ids.subList(from, Math.min(from + IN_BATCH, ids.size()))).stream()
                        .map(this::toSummary).forEach(result::add);
            }
            return result;
        } catch (DataAccessException e) {
            log.error("Erro ao conferir operacoes pendentes por id: erro={}", e.getMessage(), e);
            throw new OperationBusinessException(OperationErrorCode.OPERATION_READ_FAILED,
                    "Erro ao conferir operacoes pendentes", null, e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<OperationSummary> listSummariesByIdsAndUserId(Collection<Long> operationIds, String userId) {
        if (operationIds.isEmpty()) {
            return List.of();
        }
        try {
            // IN em lotes de 1000: a página do extrato é pequena, mas a porta aceita qualquer lista.
            List<Long> ids = List.copyOf(operationIds);
            List<OperationSummary> result = new ArrayList<>();
            for (int from = 0; from < ids.size(); from += IN_BATCH) {
                repository.findSummariesByIdsAndUserId(ids.subList(from, Math.min(from + IN_BATCH, ids.size())), userId)
                        .stream()
                        .map(op -> new OperationSummary(op.getId(), op.getType(), op.getDate(), op.getField().getId(),
                                op.getField().getIdentification()))
                        .forEach(result::add);
            }
            return result;
        } catch (DataAccessException e) {
            log.error("Erro ao buscar resumos de operacoes por id: erro={}", e.getMessage(), e);
            throw new OperationBusinessException(OperationErrorCode.OPERATION_READ_FAILED,
                    "Erro ao buscar resumos de operacoes", null, e);
        }
    }

    private PendingOperationSummary toSummary(OperationJpaEntity op) {
        return new PendingOperationSummary(op.getId(), op.getField().getFarm().getUserId(), op.getField().getId(),
                op.getField().getIdentification(), op.getField().getFarm().getId(), op.getField().getFarm().getName(),
                op.getType(), op.getDate(), op.getType() == OperationType.PLANTING && op.getZarcProof() != null
                        && ZarcPlantingProof.isOutOfWindow(op.getZarcProof().getStatus()));
    }
}
