package com.safralogic.backend.modules.visit.infrastructure.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.safralogic.backend.modules.visit.domain.enums.VisitStatus;
import com.safralogic.backend.modules.visit.infrastructure.repository.entity.VisitJpaEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface VisitRepository extends JpaRepository<VisitJpaEntity, Long> {

    @Query("SELECT v FROM VisitJpaEntity v WHERE v.cycleId = :cycleId ORDER BY v.date DESC, v.horaInicio DESC")
    Page<VisitJpaEntity> findAllByCycleId(@Param("cycleId") Long cycleId, Pageable pageable);

    /** Só visitas ativas (@SQLRestriction); sempre restrita ao usuário que enviou. */
    Optional<VisitJpaEntity> findByUsuarioIdAndClientRequestId(String usuarioId, UUID clientRequestId);

    boolean existsByCycleIdAndStatus(Long cycleId, VisitStatus status);

    /** Containing escapa os curingas do LIKE: a chave é procurada como texto literal. */
    List<VisitJpaEntity> findAllByFotosContaining(String text);
}
