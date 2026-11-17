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

    /**
     * Fora o laudo só de granulometria (alguma camada com areia ou silte e nenhuma com teor químico): ele é feito
     * uma vez, a textura não muda, e não é a análise química que o alerta de laudo vencido acompanha. O laudo de
     * química, mesmo com a textura junto, e o sem camadas continuam contando.
     */
    String NOT_GRANULOMETRY_ONLY = """
              and not (
                exists (select 1 from SoilAnalysisLayerJpaEntity g
                        where g.soilAnalysisId = a.id and (g.sandPercent is not null or g.siltPercent is not null))
                and not exists (select 1 from SoilAnalysisLayerJpaEntity c
                        where c.soilAnalysisId = a.id and (c.calcium is not null or c.magnesium is not null
                            or c.potassium is not null or c.aluminum is not null or c.potentialAcidity is not null
                            or c.phWater is not null or c.phCacl2 is not null or c.smpIndex is not null
                            or c.phosphorus is not null or c.organicMatter is not null)))
            """;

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
            """ + NOT_GRANULOMETRY_ONLY + """
            group by a.fieldId
            """)
    List<Object[]> latestCreatedAtByField(@Param("statuses") Collection<ExtractionStatus> statuses);

    /** Como {@link #latestCreatedAtByField}, só dos talhões dados (os do usuário). */
    @Query("""
            select a.fieldId, max(a.createdAt) from SoilAnalysisJpaEntity a
            where a.extractionStatus in :statuses and a.createdAt is not null and a.fieldId in :fieldIds
            """ + NOT_GRANULOMETRY_ONLY + """
            group by a.fieldId
            """)
    List<Object[]> latestCreatedAtByFieldIn(@Param("statuses") Collection<ExtractionStatus> statuses,
            @Param("fieldIds") Collection<Long> fieldIds);

    /** Mesmo, para talhões ligados por amostra (EXT-09) a um laudo de outro talhão, só dos talhões dados. */
    @Query("""
            select l.fieldId, max(a.createdAt) from SoilAnalysisLayerJpaEntity l, SoilAnalysisJpaEntity a
            where a.id = l.soilAnalysisId and l.fieldId in :fieldIds
              and a.extractionStatus in :statuses and a.createdAt is not null
            """ + NOT_GRANULOMETRY_ONLY + """
            group by l.fieldId
            """)
    List<Object[]> latestCreatedAtByLinkedFieldIn(@Param("statuses") Collection<ExtractionStatus> statuses,
            @Param("fieldIds") Collection<Long> fieldIds);

    /** Mesmo, para talhões ligados por amostra (EXT-09) a um laudo de outro talhão. */
    @Query("""
            select l.fieldId, max(a.createdAt) from SoilAnalysisLayerJpaEntity l, SoilAnalysisJpaEntity a
            where a.id = l.soilAnalysisId and l.fieldId is not null
              and a.extractionStatus in :statuses and a.createdAt is not null
            """ + NOT_GRANULOMETRY_ONLY + """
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
