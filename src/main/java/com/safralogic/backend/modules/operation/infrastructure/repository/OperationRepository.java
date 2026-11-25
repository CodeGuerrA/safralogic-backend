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

       /*
        * O dono não entra por junção: o módulo de talhões informa os talhões do usuário (fieldIds), e o
        * chamador confere o dono de uma operação avulsa pelo talhão dela. Assim a operação de outro usuário
        * continua indistinguível de uma que não existe.
        */
       @Query(value = "SELECT op FROM OperationJpaEntity op WHERE op.fieldId IN :fieldIds", countQuery = "SELECT COUNT(op) FROM OperationJpaEntity op WHERE op.fieldId IN :fieldIds")
       Page<OperationJpaEntity> findAllByFieldIdIn(@Param("fieldIds") Collection<Long> fieldIds, Pageable pageable);

       /*
        * Pela chave estrangeira, sem junção com o talhão: a cascata do FieldDeletedEvent roda com o
        * talhão já desativado, e a junção que o nome derivado gerava aplicava o @SQLRestriction do
        * talhão e não achava nenhuma operação (ficavam ativas). Mesmo padrão de FieldRepository.findByFarmId.
        */
       @Query("SELECT op FROM OperationJpaEntity op WHERE op.fieldId = :fieldId")
       List<OperationJpaEntity> findByFieldId(@Param("fieldId") Long fieldId);

       /** Trava a linha até o fim da transação: o If-Match e a gravação não deixam outro PUT passar no meio. */
       @Lock(LockModeType.PESSIMISTIC_WRITE)
       @Query("SELECT op FROM OperationJpaEntity op WHERE op.id = :id")
       Optional<OperationJpaEntity> lockById(@Param("id") Long id);

       /**
        * O talhão de uma operação EXCLUÍDA (nulo se não houver). Nativa porque o @SQLRestriction esconde as
        * linhas inativas de todo JPQL; o dono e o talhão ativo são conferidos depois, pelo módulo de talhões.
        */
       @Query(value = "SELECT field_id FROM operations WHERE id = :id AND active = false", nativeQuery = true)
       Long findInactiveFieldId(@Param("id") Long id);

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

       /** Operações dos talhões dados (os do usuário que casam com o nome), da mais antiga à mais nova. */
       @Query("SELECT op FROM OperationJpaEntity op WHERE op.fieldId IN :fieldIds ORDER BY op.date ASC, op.time ASC")
       List<OperationJpaEntity> findAllByFieldIdIn(@Param("fieldIds") Collection<Long> fieldIds);

       /** Agenda do usuário: só as pendentes, de hoje em diante, nos talhões dados. */
       @Query("SELECT op FROM OperationJpaEntity op " +
                     "WHERE op.fieldId IN :fieldIds " +
                     "AND op.status = com.safralogic.backend.modules.operation.domain.enums.OperationStatus.PENDING " +
                     "AND op.date >= :today " +
                     "ORDER BY op.date ASC, op.time ASC")
       List<OperationJpaEntity> findAllScheduledByFieldIdIn(@Param("fieldIds") Collection<Long> fieldIds,
                     @Param("today") LocalDate today);

       /** Pendentes de todos os usuários numa janela de datas; usada pelo job de alertas. */
       @Query("SELECT op FROM OperationJpaEntity op " +
                     "WHERE op.status = com.safralogic.backend.modules.operation.domain.enums.OperationStatus.PENDING " +
                     "AND op.date BETWEEN :from AND :until " +
                     "ORDER BY op.date ASC, op.id ASC")
       List<OperationJpaEntity> findPendingBetween(@Param("from") LocalDate from, @Param("until") LocalDate until);

       /** Pendentes dos talhões dados (os de UM usuário) numa janela de datas; lida na abertura do sino e da lista. */
       @Query("SELECT op FROM OperationJpaEntity op " +
                     "WHERE op.fieldId IN :fieldIds " +
                     "AND op.status = com.safralogic.backend.modules.operation.domain.enums.OperationStatus.PENDING " +
                     "AND op.date BETWEEN :from AND :until " +
                     "ORDER BY op.date ASC, op.id ASC")
       List<OperationJpaEntity> findPendingBetweenByFieldIdIn(@Param("fieldIds") Collection<Long> fieldIds,
                     @Param("from") LocalDate from, @Param("until") LocalDate until);

       @Query("SELECT op FROM OperationJpaEntity op " +
                     "WHERE op.status = com.safralogic.backend.modules.operation.domain.enums.OperationStatus.PENDING " +
                     "AND op.id IN :ids")
       List<OperationJpaEntity> findPendingByIds(@Param("ids") java.util.Collection<Long> ids);

       /** Pendentes dos talhões dados (os do usuário que casam com o nome). */
       @Query("SELECT op FROM OperationJpaEntity op " +
                     "WHERE op.fieldId IN :fieldIds " +
                     "AND op.status = com.safralogic.backend.modules.operation.domain.enums.OperationStatus.PENDING " +
                     "ORDER BY op.date ASC, op.time ASC")
       List<OperationJpaEntity> findPendingByFieldIdIn(@Param("fieldIds") Collection<Long> fieldIds);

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
