package com.safralogic.backend.modules.cycle.infrastructure.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.safralogic.backend.modules.cycle.domain.enums.CycleStatus;
import com.safralogic.backend.modules.cycle.infrastructure.repository.entity.CycleJpaEntity;

@Repository
public interface CycleRepository extends JpaRepository<CycleJpaEntity, Long> {

    @Query("SELECT c FROM CycleJpaEntity c WHERE c.field.id = :fieldId AND c.status = :status")
    Optional<CycleJpaEntity> findByFieldIdAndStatus(
            @Param("fieldId") Long fieldId,
            @Param("status") CycleStatus status);

    @Query("SELECT COUNT(c) > 0 FROM CycleJpaEntity c WHERE c.field.id = :fieldId AND c.status = :status")
    boolean existsByFieldIdAndStatus(@Param("fieldId") Long fieldId, @Param("status") CycleStatus status);

    @Query("SELECT COUNT(c) > 0 FROM CycleJpaEntity c WHERE c.field.farm.id = :farmId AND c.status = :status")
    boolean existsByFarmIdAndStatus(@Param("farmId") Long farmId, @Param("status") CycleStatus status);

    @Query("SELECT COUNT(c) > 0 FROM CycleJpaEntity c WHERE c.field.farm.producer.id = :producerId AND c.status = :status")
    boolean existsByProducerIdAndStatus(@Param("producerId") Long producerId, @Param("status") CycleStatus status);

    /** Sempre restrita a quem enviou: o UUID sozinho nunca localiza a safra de outra pessoa. */
    Optional<CycleJpaEntity> findByCreatedByAndClientRequestId(String createdBy, UUID clientRequestId);

    @Query("SELECT c FROM CycleJpaEntity c WHERE c.field.id = :fieldId ORDER BY c.startDate DESC")
    List<CycleJpaEntity> findAllByFieldId(@Param("fieldId") Long fieldId);

    /**
     * Ids das safras do usuário cujo nome casa com o padrão (minúsculas, sem acento, curingas escapados com "!").
     * O dono (o do talhão da safra) é a primeira condição e o texto entra só por parâmetro.
     */
    @Query("""
            SELECT c.id FROM CycleJpaEntity c
            WHERE c.field.farm.userId = :userId
              AND cast(function('translate', lower(c.name), :accents, :plain) as string) LIKE :pattern ESCAPE '!'
            """)
    List<Long> findIdsByUserIdAndNameLike(@Param("userId") String userId, @Param("pattern") String pattern,
            @Param("accents") String accents, @Param("plain") String plain);
}
