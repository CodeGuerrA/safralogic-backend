package com.safralogic.backend.modules.visit.infrastructure.repository.adapter;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Optional;
import java.util.UUID;

import org.springframework.dao.DataAccessException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.field.infrastructure.repository.entity.FieldJpaEntity;
import com.safralogic.backend.modules.visit.application.exception.VisitBusinessException;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.enums.VisitErrorCode;
import com.safralogic.backend.modules.visit.domain.enums.VisitStatus;
import com.safralogic.backend.modules.visit.domain.port.VisitFindPort;
import com.safralogic.backend.modules.visit.domain.port.VisitLockPort;
import com.safralogic.backend.modules.visit.domain.port.VisitPhotoLookupPort;
import com.safralogic.backend.modules.visit.domain.port.VisitListPort;
import com.safralogic.backend.modules.visit.infrastructure.repository.VisitRepository;
import com.safralogic.backend.modules.visit.infrastructure.repository.entity.VisitJpaEntity;
import com.safralogic.backend.modules.visit.infrastructure.repository.mapper.VisitPersistenceMapper;
import com.safralogic.backend.shared.pagination.PageQuery;
import com.safralogic.backend.shared.pagination.PageResult;
import com.safralogic.backend.shared.pagination.SpringPages;

import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class VisitQueryAdapter implements VisitFindPort, VisitLockPort, VisitPhotoLookupPort, VisitListPort {

    private final VisitRepository repository;
    private final VisitPersistenceMapper mapper;

    @Override
    @Transactional(readOnly = true)
    public Optional<Visit> findById(Long id) {
        try {
            log.debug("Buscando visita por id: id={}", id);
            return repository.findById(id).map(mapper::toDomainEntity);
        } catch (DataAccessException e) {
            log.error("Erro ao buscar visita: id={}, erro={}", id, e.getMessage(), e);
            throw new VisitBusinessException(VisitErrorCode.VISIT_READ_FAILED,
                    "Erro ao buscar visita por ID", e);
        }
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<Visit> findByIdForUpdate(Long id) {
        try {
            log.debug("Buscando visita com trava: id={}", id);
            return repository.lockById(id).map(mapper::toDomainEntity);
        } catch (DataAccessException e) {
            log.error("Erro ao buscar visita com trava: id={}, erro={}", id, e.getMessage(), e);
            throw new VisitBusinessException(VisitErrorCode.VISIT_READ_FAILED,
                    "Erro ao buscar visita por ID", e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Visit> findByUserIdAndClientRequestId(String userId, UUID clientRequestId) {
        try {
            return repository.findByUserIdAndClientRequestId(userId, clientRequestId)
                    .map(mapper::toDomainEntity);
        } catch (DataAccessException e) {
            log.error("Erro ao buscar visita por clientRequestId: erro={}", e.getMessage(), e);
            throw new VisitBusinessException(VisitErrorCode.VISIT_READ_FAILED,
                    "Erro ao buscar visita por identificador de envio", e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<Visit> findAllByOwner(String userId, Long fieldId, LocalDate from, LocalDate to,
            PageQuery pageQuery) {
        Pageable pageable = SpringPages.toPageable(pageQuery);
        try {
            log.debug("Listando visitas do usuário: fieldId={}, from={}, to={}", fieldId, from, to);
            Page<VisitJpaEntity> page = repository.findAll(ownedBy(userId, fieldId, from, to), pageable);
            List<Long> ids = page.getContent().stream().map(VisitJpaEntity::getId).toList();
            if (!ids.isEmpty()) {
                repository.fetchDiagnosticItems(ids);
            }
            return SpringPages.toResult(page.map(mapper::toDomainEntity));
        } catch (DataAccessException e) {
            log.error("Erro ao listar visitas do usuário: erro={}", e.getMessage(), e);
            throw new VisitBusinessException(VisitErrorCode.VISIT_READ_FAILED,
                    "Erro ao listar visitas do usuário", e);
        }
    }

    /** O dono entra na consulta (subconsulta pelos talhões das fazendas dele); filtros nulos não entram. */
    private static Specification<VisitJpaEntity> ownedBy(String userId, Long fieldId, LocalDate from, LocalDate to) {
        return (visit, query, cb) -> {
            Subquery<Long> ownedFields = query.subquery(Long.class);
            Root<FieldJpaEntity> field = ownedFields.from(FieldJpaEntity.class);
            ownedFields.select(field.get("id")).where(cb.equal(field.get("farm").get("userId"), userId));

            List<Predicate> predicates = new ArrayList<>();
            predicates.add(visit.get("fieldId").in(ownedFields));
            if (fieldId != null) {
                predicates.add(cb.equal(visit.get("fieldId"), fieldId));
            }
            if (from != null) {
                predicates.add(cb.greaterThanOrEqualTo(visit.get("date"), from));
            }
            if (to != null) {
                predicates.add(cb.lessThanOrEqualTo(visit.get("date"), to));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<Visit> findAllByCycleId(Long cycleId, PageQuery pageQuery) {
        Pageable pageable = SpringPages.toPageable(pageQuery);
        try {
            log.debug("Listando visitas do ciclo: cycleId={}", cycleId);
            return SpringPages.toResult(repository.findAllByCycleId(cycleId, pageable).map(mapper::toDomainEntity));
        } catch (DataAccessException e) {
            log.error("Erro ao listar visitas do ciclo: cycleId={}, erro={}", cycleId, e.getMessage(), e);
            throw new VisitBusinessException(VisitErrorCode.VISIT_READ_FAILED,
                    "Erro ao listar visitas do ciclo", e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<Visit> findAllWithPhoto(String objectKey, String userId) {
        // Aspa de fechamento: a chave termina um item da lista JSON (sozinha ou no fim da URL antiga).
        return repository.findAllByPhotosContainingAndOwner(objectKey + "\"", userId).stream()
                .map(mapper::toDomainEntity).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existsOpenByCycleId(Long cycleId) {
        log.debug("Verificando visitas abertas no ciclo: cycleId={}", cycleId);
        return repository.existsByCycleIdAndStatus(cycleId, VisitStatus.OPEN);
    }
}
