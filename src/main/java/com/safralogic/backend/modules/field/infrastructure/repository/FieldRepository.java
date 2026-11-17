package com.safralogic.backend.modules.field.infrastructure.repository;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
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

        /** Talhões do usuário com a fazenda (só ativos); o dono vem da fazenda. */
        @Query("SELECT fi FROM FieldJpaEntity fi JOIN FETCH fi.farm fa WHERE fa.userId = :userId")
        List<FieldJpaEntity> findWithFarmByUserId(@Param("userId") String userId);

        /** Talhão com a fazenda e o dono (só ativos), para rotina do sistema. */
        @Query("SELECT fi FROM FieldJpaEntity fi JOIN FETCH fi.farm fa WHERE fi.id IN :ids")
        List<FieldJpaEntity> findWithFarmByIds(@Param("ids") java.util.Collection<Long> ids);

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
         * Quantos talhões EXCLUÍDOS deste id o usuário pode restaurar. Nativa porque o @SQLRestriction
         * esconde as linhas inativas de toda consulta JPQL; o dono é filtrado aqui, na mesma consulta,
         * pela fazenda (que precisa estar ativa).
         */
        @Query(value = "SELECT COUNT(*) FROM fields f JOIN farms fa ON fa.id = f.farm_id "
                        + "WHERE f.id = :id AND f.active = false AND fa.active = true AND fa.user_id = :userId", nativeQuery = true)
        long countRestorable(@Param("id") Long id, @Param("userId") String userId);

        @Modifying(flushAutomatically = true, clearAutomatically = true)
        @Query(value = "UPDATE fields SET active = true, deactivated_at = NULL, updated_at = :now "
                        + "WHERE id = :id AND active = false", nativeQuery = true)
        int reactivate(@Param("id") Long id, @Param("now") LocalDateTime now);

        /**
         * Lista todos os talhões ativos de uma fazenda garantindo o vínculo com o
         * usuário.
         *
         * O dono entra na própria consulta (fi.farm.userId), e a consulta de contagem é escrita à mão
         * para o Hibernate não derivar uma contagem com junções desnecessárias. O
         * @SQLRestriction("active = true") da entidade já filtra os inativos.
         *
         * @param farmId   ID da fazenda
         * @param userId   ID do usuário (JWT Subject)
         * @param pageable parâmetros de paginação e ordenação
         * @return página de talhões ativos
         */
        @Query(value = "SELECT fi FROM FieldJpaEntity fi WHERE fi.farm.id = :farmId AND fi.farm.userId = :userId", countQuery = "SELECT COUNT(fi) FROM FieldJpaEntity fi WHERE fi.farm.id = :farmId AND fi.farm.userId = :userId")
        Page<FieldJpaEntity> findAllByFarmIdAndFarmUserId(@Param("farmId") Long farmId, @Param("userId") String userId,
                        Pageable pageable);

        /**
         * Lista todos os talhões ativos vinculados ao usuário (Global).
         *
         * @param userId   ID do usuário (JWT Subject)
         * @param pageable parâmetros de paginação e ordenação
         * @return página de talhões ativos
         */
        @Query(value = "SELECT fi FROM FieldJpaEntity fi WHERE fi.farm.userId = :userId", countQuery = "SELECT COUNT(fi) FROM FieldJpaEntity fi WHERE fi.farm.userId = :userId")
        Page<FieldJpaEntity> findAllByFarmUserId(@Param("userId") String userId, Pageable pageable);

        // Lista todos os talhões ativos de uma fazenda (sem paginação — usado na
        // cascata de soft delete)
        @Query("SELECT fi FROM FieldJpaEntity fi WHERE fi.farm.id = :farmId")
        List<FieldJpaEntity> findByFarmId(@Param("farmId") Long farmId);

        /**
         * Busca um talhão pelo nome (parcial/case-insensitive) vinculado a um usuário.
         *
         * @param userId         ID do usuário
         * @param identification Nome ou parte do nome do talhão
         * @return Lista de talhões que batem com o critério
         */
        @Query("SELECT fi FROM FieldJpaEntity fi WHERE fi.farm.userId = :userId AND LOWER(fi.identification) LIKE LOWER(CONCAT('%', :identification, '%'))")
        List<FieldJpaEntity> findByUserIdAndIdentification(@Param("userId") String userId,
                        @Param("identification") String identification);

        // Buscar talhões por nome da fazenda
        @Query("SELECT fi FROM FieldJpaEntity fi WHERE fi.farm.userId = :userId AND LOWER(fi.farm.name) LIKE LOWER(CONCAT('%', :farmName, '%'))")
        List<FieldJpaEntity> findByFarmNameAndUserId(@Param("farmName") String farmName,
                        @Param("userId") String userId);

        /**
         * Ids dos talhões do usuário cuja identificação casa com o padrão (minúsculas, sem acento, curingas
         * escapados com "!"). O dono é a primeira condição e o texto entra só por parâmetro; translate() tira os
         * acentos sem depender da extensão unaccent.
         */
        @Query("""
                        SELECT fi.id FROM FieldJpaEntity fi
                        WHERE fi.farm.userId = :userId
                          AND cast(function('translate', lower(fi.identification), :accents, :plain) as string) LIKE :pattern ESCAPE '!'
                        """)
        List<Long> findIdsByUserIdAndIdentificationLike(@Param("userId") String userId,
                        @Param("pattern") String pattern, @Param("accents") String accents,
                        @Param("plain") String plain);
}
