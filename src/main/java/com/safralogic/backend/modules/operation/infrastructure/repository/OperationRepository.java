package com.safralogic.backend.modules.operation.infrastructure.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.safralogic.backend.modules.operation.domain.enums.OperationStatus;
import com.safralogic.backend.modules.operation.infrastructure.repository.entity.OperationJpaEntity;

public interface OperationRepository extends JpaRepository<OperationJpaEntity, Long> {

       @Query(value = "SELECT op FROM OperationJpaEntity op WHERE op.field.farm.userId = :userId", countQuery = "SELECT COUNT(op) FROM OperationJpaEntity op WHERE op.field.farm.userId = :userId")
       Page<OperationJpaEntity> findAllByUserId(@Param("userId") String userId, Pageable pageable);

       /*
        * O dono entra na consulta, não numa conferência depois de carregar: assim a
        * operação de outro usuário é indistinguível de uma que não existe, e o
        * chamador não consegue nem confirmar que aquele id existe.
        */
       @Query("SELECT op FROM OperationJpaEntity op WHERE op.id = :id AND op.field.farm.userId = :userId")
       Optional<OperationJpaEntity> findByIdAndUserId(@Param("id") Long id, @Param("userId") String userId);

       List<OperationJpaEntity> findByFieldId(Long fieldId);

       /** Só operações ativas (@SQLRestriction); sempre restrita ao usuário que enviou. */
       Optional<OperationJpaEntity> findByCreatedByAndClientRequestId(String createdBy, UUID clientRequestId);

       @Query("SELECT op FROM OperationJpaEntity op WHERE op.cycleId = :cycleId ORDER BY op.date DESC")
       Page<OperationJpaEntity> findByCycleId(@Param("cycleId") Long cycleId, Pageable pageable);

       boolean existsByCycleIdAndStatus(Long cycleId, OperationStatus status);

       @Query("SELECT op FROM OperationJpaEntity op WHERE op.field.farm.userId = :userId AND op.date >= :startDate AND op.date < :endDate ORDER BY op.field.farm.name ASC, op.field.id ASC, op.date ASC")
       List<OperationJpaEntity> findByUserIdAndDateBetween(
                     @Param("userId") String userId,
                     @Param("startDate") LocalDate startDate,
                     @Param("endDate") LocalDate endDate);

       // JOIN FETCH em field → farm → producer evita N+1 ao usar OperationDetailsMapper e OperationAIMapper
       @Query("SELECT op FROM OperationJpaEntity op " +
                     "JOIN FETCH op.field f " +
                     "JOIN FETCH f.farm fa " +
                     "JOIN FETCH fa.producer p " +
                     "WHERE LOWER(f.identification) LIKE LOWER(CONCAT('%', :fieldName, '%')) " +
                     "AND fa.userId = :userId " +
                     "ORDER BY op.date ASC, op.time ASC")
       List<OperationJpaEntity> findAllByFieldNameAndUserId(
                     @Param("fieldName") String fieldName,
                     @Param("userId") String userId);

       @Query("SELECT op FROM OperationJpaEntity op " +
                     "JOIN FETCH op.field f " +
                     "JOIN FETCH f.farm fa " +
                     "JOIN FETCH fa.producer p " +
                     "WHERE fa.userId = :userId " +
                     "ORDER BY op.date ASC, op.time ASC")
       List<OperationJpaEntity> findAllScheduledByUserId(@Param("userId") String userId);

       /**
        * Busca todas as operações no status PENDING vinculadas a um talhão específico
        * por nome (parcial/case-insensitive) e por ID do usuário logado.
        */
       @Query("SELECT op FROM OperationJpaEntity op " +
                     "JOIN FETCH op.field f " +
                     "JOIN FETCH f.farm fa " +
                     "JOIN FETCH fa.producer p " +
                     "WHERE LOWER(f.identification) LIKE LOWER(CONCAT('%', :fieldName, '%')) " +
                     "AND fa.userId = :userId " +
                     "AND op.status = com.safralogic.backend.modules.operation.domain.enums.OperationStatus.PENDING " +
                     "ORDER BY op.date ASC, op.time ASC")
       List<OperationJpaEntity> findPendingByFieldNameAndUserId(
                     @Param("fieldName") String fieldName,
                     @Param("userId") String userId);

}
