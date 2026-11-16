package com.safralogic.backend.modules.soilanalysis.infrastructure.repository;

import java.time.LocalDateTime;
import java.util.UUID;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.safralogic.backend.modules.soilanalysis.domain.enums.ConsistencyStatus;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ExtractionStatus;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.entity.SoilAnalysisJpaEntity;

public interface SoilAnalysisRepository extends JpaRepository<SoilAnalysisJpaEntity, Long> {

    /** Sempre restrita a quem enviou: o UUID sozinho nunca localiza o laudo de outra pessoa. */
    Optional<SoilAnalysisJpaEntity> findByCreatedByAndClientRequestId(String createdBy, UUID clientRequestId);

    /** A chave do PDF no MinIO (a entidade declara unique = true; o findFirst fica por cautela, e a restrição no banco real não foi conferida). */
    Optional<SoilAnalysisJpaEntity> findFirstByObjectKey(String objectKey);

    Page<SoilAnalysisJpaEntity> findAllByCycleId(Long cycleId, Pageable pageable);

    List<SoilAnalysisJpaEntity> findAllByCycleId(Long cycleId);

    @Query("""
            select a from SoilAnalysisJpaEntity a
            where a.cycleId = :cycleId
               or a.id in (select l.soilAnalysisId from SoilAnalysisLayerJpaEntity l where l.fieldId = :fieldId)
            """)
    Page<SoilAnalysisJpaEntity> findAllByCycleIdOrLinkedFieldId(@Param("cycleId") Long cycleId,
            @Param("fieldId") Long fieldId, Pageable pageable);

    /** Último envio de laudo lido por talhão do próprio laudo; a coluna é a data de gravação. */
    @Query("""
            select a.fieldId, max(a.createdAt) from SoilAnalysisJpaEntity a
            where a.extractionStatus in :statuses and a.createdAt is not null
            group by a.fieldId
            """)
    List<Object[]> latestCreatedAtByField(@Param("statuses") Collection<ExtractionStatus> statuses);

    /** Como {@link #latestCreatedAtByField}, só dos talhões dados (os do usuário). */
    @Query("""
            select a.fieldId, max(a.createdAt) from SoilAnalysisJpaEntity a
            where a.extractionStatus in :statuses and a.createdAt is not null and a.fieldId in :fieldIds
            group by a.fieldId
            """)
    List<Object[]> latestCreatedAtByFieldIn(@Param("statuses") Collection<ExtractionStatus> statuses,
            @Param("fieldIds") Collection<Long> fieldIds);

    /** Mesmo, para talhões ligados por amostra (EXT-09) a um laudo de outro talhão, só dos talhões dados. */
    @Query("""
            select l.fieldId, max(a.createdAt) from SoilAnalysisLayerJpaEntity l, SoilAnalysisJpaEntity a
            where a.id = l.soilAnalysisId and l.fieldId in :fieldIds
              and a.extractionStatus in :statuses and a.createdAt is not null
            group by l.fieldId
            """)
    List<Object[]> latestCreatedAtByLinkedFieldIn(@Param("statuses") Collection<ExtractionStatus> statuses,
            @Param("fieldIds") Collection<Long> fieldIds);

    /** Mesmo, para talhões ligados por amostra (EXT-09) a um laudo de outro talhão. */
    @Query("""
            select l.fieldId, max(a.createdAt) from SoilAnalysisLayerJpaEntity l, SoilAnalysisJpaEntity a
            where a.id = l.soilAnalysisId and l.fieldId is not null
              and a.extractionStatus in :statuses and a.createdAt is not null
            group by l.fieldId
            """)
    List<Object[]> latestCreatedAtByLinkedField(@Param("statuses") Collection<ExtractionStatus> statuses);

    /**
     * Para cada extração do laboratório no status pedido, da mais nova para a mais
     * antiga, se alguma camada tem um dos status de conferência dados. A página limita
     * a janela; uma consulta só, sem trazer as camadas.
     */
    @Query("""
            select case when exists (
                select 1 from SoilAnalysisLayerJpaEntity l
                where l.soilAnalysisId = a.id and l.consistencyStatus in :layerStatuses)
            then true else false end
            from SoilAnalysisJpaEntity a
            where a.labName = :labName and a.extractionStatus = :status
            order by a.extractedAt desc, a.id desc
            """)
    List<Boolean> findRecentLayerStatusMatches(@Param("labName") String labName,
            @Param("status") ExtractionStatus status,
            @Param("layerStatuses") Collection<ConsistencyStatus> layerStatuses, Pageable pageable);

    /**
     * Passa o laudo para a situação dada só se ela ainda não for essa; devolve as linhas mudadas (0 ou 1).
     * O updated_at anda junto, porque a atualização em massa não passa pelo @PreUpdate da entidade.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update SoilAnalysisJpaEntity a
            set a.extractionStatus = :status, a.updatedAt = :now
            where a.id = :id and (a.extractionStatus is null or a.extractionStatus <> :status)
            """)
    int updateStatusUnlessAlready(@Param("id") Long id, @Param("status") ExtractionStatus status,
            @Param("now") LocalDateTime now);
}
