package com.safralogic.backend.modules.operation.infrastructure.repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.safralogic.backend.modules.operation.domain.dto.response.CycleCostSummary;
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

       /** Mesma consulta com o dono, travando a linha até o fim da transação (ler-alterar-gravar sem perder o outro). */
       @Lock(LockModeType.PESSIMISTIC_WRITE)
       @Query("SELECT op FROM OperationJpaEntity op WHERE op.id = :id AND op.field.farm.userId = :userId")
       Optional<OperationJpaEntity> lockByIdAndUserId(@Param("id") Long id, @Param("userId") String userId);

       /*
        * Pela chave estrangeira, sem junção com o talhão: a cascata do FieldDeletedEvent roda com o
        * talhão já desativado, e a junção que o nome derivado gerava aplicava o @SQLRestriction do
        * talhão e não achava nenhuma operação (ficavam ativas). Mesmo padrão de FieldRepository.findByFarmId.
        */
       @Query("SELECT op FROM OperationJpaEntity op WHERE op.field.id = :fieldId")
       List<OperationJpaEntity> findByFieldId(@Param("fieldId") Long fieldId);

       /** Trava a linha até o fim da transação: o If-Match e a gravação não deixam outro PUT passar no meio. */
       @Lock(LockModeType.PESSIMISTIC_WRITE)
       @Query("SELECT op FROM OperationJpaEntity op WHERE op.id = :id")
       Optional<OperationJpaEntity> lockById(@Param("id") Long id);

       /**
        * Quantas operações EXCLUÍDAS deste id o usuário pode restaurar. Nativa porque o @SQLRestriction
        * esconde as linhas inativas de todo JPQL; o dono é filtrado aqui, na mesma consulta, pelo talhão
        * (que precisa estar ativo) e pela fazenda dele.
        */
       @Query(value = "SELECT COUNT(*) FROM operations o JOIN fields f ON f.id = o.field_id "
                      + "JOIN farms fa ON fa.id = f.farm_id "
                      + "WHERE o.id = :id AND o.active = false AND f.active = true AND fa.active = true "
                      + "AND fa.user_id = :userId", nativeQuery = true)
       long countRestorable(@Param("id") Long id, @Param("userId") String userId);

       /** Grava updated_at, com o fuso de BrazilDateTime como o @PreUpdate, para a restaurada entrar no feed. */
       @Modifying(flushAutomatically = true, clearAutomatically = true)
       @Query(value = "UPDATE operations SET active = true, deactivated_at = NULL, updated_at = :now "
                      + "WHERE id = :id AND active = false", nativeQuery = true)
       int reactivate(@Param("id") Long id, @Param("now") LocalDateTime now);

       /** Só operações ativas (@SQLRestriction); sempre restrita ao usuário que enviou. */
       Optional<OperationJpaEntity> findByCreatedByAndClientRequestId(String createdBy, UUID clientRequestId);

       @Query("SELECT op FROM OperationJpaEntity op WHERE op.cycleId = :cycleId ORDER BY op.date DESC")
       Page<OperationJpaEntity> findByCycleId(@Param("cycleId") Long cycleId, Pageable pageable);

       /**
        * Só as ativas (@SQLRestriction) e sem custo, fora as cobertas pela baixa do estoque (a mesma exclusão do
        * resumo de custo da safra). A ordem é total (data, hora, id) para a página não pular nem repetir operação.
        */
       @Query("SELECT op FROM OperationJpaEntity op WHERE op.cycleId = :cycleId AND op.cost IS NULL "
                     + "AND op.id NOT IN :coveredOperationIds "
                     + "ORDER BY op.date DESC, op.time DESC, op.id DESC")
       Page<OperationJpaEntity> findWithoutCostByCycleId(@Param("cycleId") Long cycleId,
                     @Param("coveredOperationIds") Collection<Long> coveredOperationIds, Pageable pageable);

       boolean existsByCycleIdAndStatus(Long cycleId, OperationStatus status);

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

       /**
        * Resumo para o extrato do estoque: operações ativas de qualquer status, só as deste usuário (o dono
        * entra na própria consulta, pela fazenda do talhão). Uma consulta para o lote, sem N+1.
        */
       @Query("SELECT op FROM OperationJpaEntity op " +
                     "JOIN FETCH op.field f " +
                     "JOIN f.farm fa " +
                     "WHERE op.id IN :ids AND fa.userId = :userId")
       List<OperationJpaEntity> findSummariesByIdsAndUserId(@Param("ids") Collection<Long> ids,
                     @Param("userId") String userId);

       /** Agenda do usuário: só as pendentes, de hoje em diante. */
       @Query("SELECT op FROM OperationJpaEntity op " +
                     "JOIN FETCH op.field f " +
                     "JOIN FETCH f.farm fa " +
                     "JOIN FETCH fa.producer p " +
                     "WHERE fa.userId = :userId " +
                     "AND op.status = com.safralogic.backend.modules.operation.domain.enums.OperationStatus.PENDING " +
                     "AND op.date >= :today " +
                     "ORDER BY op.date ASC, op.time ASC")
       List<OperationJpaEntity> findAllScheduledByUserId(@Param("userId") String userId,
                     @Param("today") LocalDate today);

       /** Pendentes de todos os usuários numa janela de datas; usada pelo job de alertas. */
       @Query("SELECT op FROM OperationJpaEntity op " +
                     "JOIN FETCH op.field f " +
                     "JOIN FETCH f.farm fa " +
                     "WHERE op.status = com.safralogic.backend.modules.operation.domain.enums.OperationStatus.PENDING " +
                     "AND op.date BETWEEN :from AND :until " +
                     "ORDER BY op.date ASC, op.id ASC")
       List<OperationJpaEntity> findPendingBetween(@Param("from") LocalDate from, @Param("until") LocalDate until);

       /** Pendentes de UM usuário numa janela de datas (o dono vem da fazenda); lida na abertura do sino e da lista. */
       @Query("SELECT op FROM OperationJpaEntity op " +
                     "JOIN FETCH op.field f " +
                     "JOIN FETCH f.farm fa " +
                     "WHERE fa.userId = :userId " +
                     "AND op.status = com.safralogic.backend.modules.operation.domain.enums.OperationStatus.PENDING " +
                     "AND op.date BETWEEN :from AND :until " +
                     "ORDER BY op.date ASC, op.id ASC")
       List<OperationJpaEntity> findPendingBetweenByUserId(@Param("userId") String userId,
                     @Param("from") LocalDate from, @Param("until") LocalDate until);

       @Query("SELECT op FROM OperationJpaEntity op " +
                     "JOIN FETCH op.field f " +
                     "JOIN FETCH f.farm fa " +
                     "WHERE op.status = com.safralogic.backend.modules.operation.domain.enums.OperationStatus.PENDING " +
                     "AND op.id IN :ids")
       List<OperationJpaEntity> findPendingByIds(@Param("ids") java.util.Collection<Long> ids);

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


       /*
        * Custo das safras numa consulta só. SUM ignora NULL (custo não informado) e devolve NULL quando
        * nenhuma operação tem custo; o CASE conta as sem custo. O @SQLRestriction da entidade já tira as
        * operações excluídas. Expressão de construtor sem alias (Spring Data JPA, "Projections", JPQL).
        */
       @Query("""
                     SELECT new com.safralogic.backend.modules.operation.domain.dto.response.CycleCostSummary(
                            op.cycleId, SUM(op.cost), COUNT(op), SUM(CASE WHEN op.cost IS NULL AND op.id NOT IN :coveredOperationIds THEN 1L ELSE 0L END))
                     FROM OperationJpaEntity op
                     WHERE op.cycleId IN :cycleIds
                     GROUP BY op.cycleId
                     """)
       List<CycleCostSummary> summarizeCostsByCycle(@Param("cycleIds") Collection<Long> cycleIds,
                     @Param("coveredOperationIds") Collection<Long> coveredOperationIds);
}
