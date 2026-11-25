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
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

@Repository
public interface VisitRepository extends JpaRepository<VisitJpaEntity, Long>, JpaSpecificationExecutor<VisitJpaEntity> {

    /**
     * Carrega, em uma consulta só, os itens diagnósticos das visitas de uma página. Roda dentro da mesma
     * sessão: o Hibernate completa as coleções das visitas já carregadas, trocando uma consulta por visita
     * por uma consulta por página. O nome da biblioteca vem do módulo dono, em lote.
     */
    @Query("SELECT DISTINCT v FROM VisitJpaEntity v LEFT JOIN FETCH v.diagnosticItems di WHERE v.id IN :ids")
    List<VisitJpaEntity> fetchDiagnosticItems(@Param("ids") List<Long> ids);

    @Query("SELECT v FROM VisitJpaEntity v WHERE v.cycleId = :cycleId ORDER BY v.date DESC, v.startTime DESC")
    Page<VisitJpaEntity> findAllByCycleId(@Param("cycleId") Long cycleId, Pageable pageable);

    /** Só visitas ativas (@SQLRestriction); sempre restrita ao usuário que enviou. */
    Optional<VisitJpaEntity> findByUserIdAndClientRequestId(String userId, UUID clientRequestId);

    /** Trava a linha até o fim da transação: a checagem do If-Match e a gravação não deixam outro PUT passar no meio. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT v FROM VisitJpaEntity v WHERE v.id = :id")
    Optional<VisitJpaEntity> lockById(@Param("id") Long id);

    boolean existsByCycleIdAndStatus(Long cycleId, VisitStatus status);

    /**
     * Visitas ativas dos talhões informados cuja lista de fotos contém o texto. O LIKE com
     * {@code escape()} do SpEL do Spring Data escapa {@code _} e {@code %}: a chave é procurada como texto
     * literal (num {@code @Query}, só o {@code %?1%} não escapa). Os talhões são os do dono, resolvidos pelo
     * módulo de talhões, então a busca nunca percorre visita de outra conta.
     */
    @Query("SELECT v FROM VisitJpaEntity v WHERE v.photos LIKE %?#{escape([0])}% ESCAPE ?#{escapeCharacter()} "
            + "AND v.fieldId IN ?2")
    List<VisitJpaEntity> findAllByPhotosContainingAndFieldIds(String text, Collection<Long> fieldIds);
}
