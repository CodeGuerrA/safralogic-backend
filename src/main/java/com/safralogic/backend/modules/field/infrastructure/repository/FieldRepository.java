package com.safralogic.backend.modules.field.infrastructure.repository;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.UUID;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.safralogic.backend.modules.field.infrastructure.repository.entity.FieldJpaEntity;

/**
 * Repositório JPA para a entidade FieldJpaEntity.
 *
 * SEGURANÇA: Todas as queries utilizam JPQL com parâmetros nomeados (@Param),
 * gerados como PreparedStatements pelo Hibernate. Nenhum valor é concatenado
 * diretamente nas queries, eliminando o risco de SQL Injection.
 *
 */
@Repository
public interface FieldRepository extends JpaRepository<FieldJpaEntity, Long> {

        /**
         * Talhões ativos das fazendas dadas. O dono é conferido antes, pela porta do módulo de fazendas: a
         * lista de ids já vem só das fazendas do usuário.
         */
        @Query("SELECT fi FROM FieldJpaEntity fi WHERE fi.farmId IN :farmIds")
        List<FieldJpaEntity> findByFarmIdIn(@Param("farmIds") Collection<Long> farmIds);

        /**
         * Busca um talhão pelo seu ID e pelo ID da fazenda à qual pertence.
         * Garante que não é possível acessar um talhão de outra fazenda.
         *
         * @param id     ID do talhão (parâmetro nomeado — previne SQL Injection)
         * @param farmId ID da fazenda (parâmetro nomeado — previne SQL Injection)
         * @return Optional com o talhão, se encontrado e ativo
         */
        /** Só talhões ativos (@SQLRestriction); sempre restrita a quem enviou. */
        Optional<FieldJpaEntity> findByCreatedByAndClientRequestId(String createdBy, UUID clientRequestId);

        /** Trava a linha até o fim da transação: o If-Match e a gravação não deixam outro PUT passar no meio. */
        @Lock(LockModeType.PESSIMISTIC_WRITE)
        @Query("SELECT fi FROM FieldJpaEntity fi WHERE fi.id = :id")
        Optional<FieldJpaEntity> lockById(@Param("id") Long id);

        /**
         * A fazenda de um talhão EXCLUÍDO (nulo se não houver). Nativa porque o @SQLRestriction esconde as
         * linhas inativas de toda consulta JPQL; o dono e a fazenda ativa são conferidos depois, pela porta do
         * módulo de fazendas.
         */
        @Query(value = "SELECT farm_id FROM fields WHERE id = :id AND active = false", nativeQuery = true)
        Long findInactiveFarmId(@Param("id") Long id);

        @Modifying(flushAutomatically = true, clearAutomatically = true)
        @Query(value = "UPDATE fields SET active = true, deactivated_at = NULL, updated_at = :now "
                        + "WHERE id = :id AND active = false", nativeQuery = true)
        int reactivate(@Param("id") Long id, @Param("now") LocalDateTime now);

        /**
         * Lista os talhões ativos de uma fazenda. O dono é conferido antes, pela porta do módulo de fazendas, e a
         * consulta de contagem é escrita à mão para o Hibernate não derivar uma contagem com junções. O
         * @SQLRestriction("active = true") da entidade já filtra os inativos.
         */
        @Query(value = "SELECT fi FROM FieldJpaEntity fi WHERE fi.farmId = :farmId", countQuery = "SELECT COUNT(fi) FROM FieldJpaEntity fi WHERE fi.farmId = :farmId")
        Page<FieldJpaEntity> findAllByFarmId(@Param("farmId") Long farmId, Pageable pageable);

        /** Os talhões ativos das fazendas dadas (as do usuário), paginados. */
        @Query(value = "SELECT fi FROM FieldJpaEntity fi WHERE fi.farmId IN :farmIds", countQuery = "SELECT COUNT(fi) FROM FieldJpaEntity fi WHERE fi.farmId IN :farmIds")
        Page<FieldJpaEntity> findAllByFarmIdIn(@Param("farmIds") Collection<Long> farmIds, Pageable pageable);

        // Lista todos os talhões ativos de uma fazenda (sem paginação — usado na
        // cascata de soft delete)
        @Query("SELECT fi FROM FieldJpaEntity fi WHERE fi.farmId = :farmId")
        List<FieldJpaEntity> findByFarmId(@Param("farmId") Long farmId);

        /** Talhões das fazendas dadas (as do usuário) cuja identificação contém o texto (parcial, sem diferenciar maiúsculas). */
        @Query("SELECT fi FROM FieldJpaEntity fi WHERE fi.farmId IN :farmIds AND LOWER(fi.identification) LIKE LOWER(CONCAT('%', :identification, '%'))")
        List<FieldJpaEntity> findByFarmIdInAndIdentification(@Param("farmIds") Collection<Long> farmIds,
                        @Param("identification") String identification);

        /** Ids dos talhões ativos das fazendas dadas. */
        @Query("SELECT fi.id FROM FieldJpaEntity fi WHERE fi.farmId IN :farmIds")
        List<Long> findIdsByFarmIdIn(@Param("farmIds") Collection<Long> farmIds);

        /**
         * Ids dos talhões das fazendas dadas (as do usuário) cuja identificação casa com o padrão (minúsculas,
         * sem acento, curingas escapados com "!"). O texto entra só por parâmetro; translate() tira os acentos
         * sem depender da extensão unaccent.
         */
        @Query("""
                        SELECT fi.id FROM FieldJpaEntity fi
                        WHERE fi.farmId IN :farmIds
                          AND cast(function('translate', lower(fi.identification), :accents, :plain) as string) LIKE :pattern ESCAPE '!'
                        """)
        List<Long> findIdsByFarmIdInAndIdentificationLike(@Param("farmIds") Collection<Long> farmIds,
                        @Param("pattern") String pattern, @Param("accents") String accents,
                        @Param("plain") String plain);

        /**
         * Quantos talhões ativos cada fazenda dada tem (o @SQLRestriction da entidade já tira os inativos).
         * Fazenda sem talhão não aparece no resultado.
         */
        @Query("SELECT new com.safralogic.backend.modules.field.infrastructure.repository.FieldCountByFarm(fi.farmId, COUNT(fi)) "
                        + "FROM FieldJpaEntity fi WHERE fi.farmId IN :farmIds GROUP BY fi.farmId")
        List<FieldCountByFarm> countActiveByFarmIds(@Param("farmIds") Collection<Long> farmIds);
}
