package com.safralogic.backend.modules.visit.infrastructure.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.safralogic.backend.modules.visit.domain.enums.VisitStatus;
import com.safralogic.backend.modules.visit.infrastructure.repository.entity.VisitJpaEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

@Repository
public interface VisitRepository extends JpaRepository<VisitJpaEntity, Long>, JpaSpecificationExecutor<VisitJpaEntity> {

    /**
     * Carrega, em uma consulta só, os itens diagnósticos (e a biblioteca de cada um) das visitas de uma
     * página. Roda dentro da mesma sessão: o Hibernate completa as coleções das visitas já carregadas,
     * trocando uma consulta por visita por uma consulta por página.
     */
    @Query("SELECT DISTINCT v FROM VisitJpaEntity v LEFT JOIN FETCH v.diagnosticItems di LEFT JOIN FETCH di.agriLibrary WHERE v.id IN :ids")
    List<VisitJpaEntity> fetchDiagnosticItems(@Param("ids") List<Long> ids);

    @Query("SELECT v FROM VisitJpaEntity v WHERE v.cycleId = :cycleId ORDER BY v.date DESC, v.horaInicio DESC")
    Page<VisitJpaEntity> findAllByCycleId(@Param("cycleId") Long cycleId, Pageable pageable);

    /** Só visitas ativas (@SQLRestriction); sempre restrita ao usuário que enviou. */
    Optional<VisitJpaEntity> findByUsuarioIdAndClientRequestId(String usuarioId, UUID clientRequestId);

    /** Trava a linha até o fim da transação: a checagem do If-Match e a gravação não deixam outro PUT passar no meio. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT v FROM VisitJpaEntity v WHERE v.id = :id")
    Optional<VisitJpaEntity> lockById(@Param("id") Long id);

    boolean existsByCycleIdAndStatus(Long cycleId, VisitStatus status);

    /** Containing escapa os curingas do LIKE: a chave é procurada como texto literal. */
    List<VisitJpaEntity> findAllByFotosContaining(String text);
}
