package com.safralogic.backend.modules.visit.infrastructure.repository.adapter;

import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.visit.application.exception.DuplicateClientRequestException;
import com.safralogic.backend.modules.visit.application.exception.VisitBusinessException;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.enums.VisitErrorCode;
import com.safralogic.backend.modules.visit.domain.port.VisitSavePort;
import com.safralogic.backend.modules.visit.infrastructure.repository.VisitRepository;
import com.safralogic.backend.modules.visit.infrastructure.repository.entity.VisitJpaEntity;
import com.safralogic.backend.modules.visit.infrastructure.repository.mapper.VisitPersistenceMapper;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class VisitPersistenceAdapter implements VisitSavePort {

    private static final String CLIENT_REQUEST_CONSTRAINT = "uk_visits_usuario_client_request";

    private final VisitRepository repository;
    private final VisitPersistenceMapper mapper;

    @Override
    @Transactional
    public Visit save(Visit visit) {
        log.debug("Persistindo visita: fieldId={}", visit.getFieldId());
        try {
            VisitJpaEntity jpaEntity = mapper.toJpaEntity(visit);
            if (jpaEntity.getDiagnosticItems() != null) {
                jpaEntity.getDiagnosticItems().forEach(item -> item.setVisit(jpaEntity));
            }
            VisitJpaEntity saved = repository.save(jpaEntity);
            return mapper.toDomainEntity(saved);
        } catch (DataIntegrityViolationException e) {
            if (violatesClientRequestConstraint(e)) {
                log.info("Envio repetido barrado pela constraint: usuarioId={}", visit.getUsuarioId());
                throw new DuplicateClientRequestException(e);
            }
            log.error("Erro ao salvar visita: {}", e.getMessage(), e);
            throw new VisitBusinessException(VisitErrorCode.VISIT_CREATE_FAILED,
                    "Erro ao salvar visita", e);
        } catch (Exception e) {
            log.error("Erro ao salvar visita: {}", e.getMessage(), e);
            throw new VisitBusinessException(VisitErrorCode.VISIT_CREATE_FAILED,
                    "Erro ao salvar visita", e);
        }
    }


    private static boolean violatesClientRequestConstraint(Throwable error) {
        for (Throwable t = error; t != null; t = t.getCause()) {
            if (t instanceof ConstraintViolationException cve && cve.getConstraintName() != null
                    && cve.getConstraintName().toLowerCase().contains(CLIENT_REQUEST_CONSTRAINT)) {
                return true;
            }
        }
        return false;
    }
}
