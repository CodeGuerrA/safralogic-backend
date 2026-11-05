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

import com.safralogic.backend.shared.sync.IfMatchPrecondition;
import com.safralogic.backend.shared.sync.PreconditionFailedException;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class VisitPersistenceAdapter implements VisitSavePort {

    private static final String CLIENT_REQUEST_CONSTRAINT = "uk_visits_usuario_client_request";

    private final VisitRepository repository;
    private final VisitPersistenceMapper mapper;
    private final IfMatchPrecondition ifMatch;

    @Override
    @Transactional
    public Visit save(Visit visit) {
        log.debug("Persistindo visita: fieldId={}", visit.getFieldId());
        try {
            if (visit.getId() != null) {
                // PUT/PATCH com If-Match: trava a linha e confere a versão na mesma transação da gravação.
                repository.lockById(visit.getId())
                        .ifPresent(current -> ifMatch.verify(current.getCreatedAt(), current.getUpdatedAt()));
            }
            VisitJpaEntity jpaEntity = mapper.toJpaEntity(visit);
            if (jpaEntity.getDiagnosticItems() != null) {
                jpaEntity.getDiagnosticItems().forEach(item -> item.setVisit(jpaEntity));
            }
            // saveAndFlush: o @PreUpdate roda no flush; sem ele o domínio devolvido vem com o updatedAt antigo
            // e o ETag da resposta do PUT seria o da versão anterior.
            VisitJpaEntity saved = repository.saveAndFlush(jpaEntity);
            return mapper.toDomainEntity(saved);
        } catch (DataIntegrityViolationException e) {
            if (violatesClientRequestConstraint(e)) {
                log.info("Envio repetido barrado pela constraint: usuarioId={}", visit.getUsuarioId());
                throw new DuplicateClientRequestException(e);
            }
            log.error("Erro ao salvar visita: {}", e.getMessage(), e);
            throw new VisitBusinessException(VisitErrorCode.VISIT_CREATE_FAILED,
                    "Erro ao salvar visita", e);
        } catch (PreconditionFailedException e) {
            throw e;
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
