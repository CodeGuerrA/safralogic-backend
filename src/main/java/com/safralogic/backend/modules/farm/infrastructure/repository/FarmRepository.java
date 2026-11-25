package com.safralogic.backend.modules.farm.infrastructure.repository;

import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import java.util.Collection;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.safralogic.backend.modules.farm.infrastructure.repository.entity.FarmJpaEntity;

/**
 * Repositório JPA para a entidade FarmJpaEntity.
 *
 * SEGURANÇA: Todas as queries utilizam JPQL com parâmetros nomeados (@Param),
 * gerados como PreparedStatements pelo Hibernate. Nenhum valor é concatenado
 * diretamente nas queries, eliminando o risco de SQL Injection.
 *
 * SOFT DELETE: A @SQLRestriction("active = true") na entidade FarmJpaEntity
 * garante que apenas fazendas ativas são retornadas automaticamente em todas as
 * queries, sem necessidade de filtrar manualmente no JPQL.
 */
@Repository
public interface FarmRepository extends JpaRepository<FarmJpaEntity, Long> {

    // Busca uma fazenda pelo ID garantindo que pertence ao usuário (isolamento de
    // dados)
    @Query("SELECT f FROM FarmJpaEntity f WHERE f.id = :id AND f.userId = :userId")
    Optional<FarmJpaEntity> findByIdAndUserId(@Param("id") Long id, @Param("userId") String userId);

    /** Só fazendas ativas (@SQLRestriction); sempre restrita ao usuário que enviou. */
    Optional<FarmJpaEntity> findByUserIdAndClientRequestId(String userId, UUID clientRequestId);

    /** Trava a linha até o fim da transação: o If-Match e a gravação não deixam outro PUT passar no meio. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT f FROM FarmJpaEntity f WHERE f.id = :id AND f.userId = :userId")
    Optional<FarmJpaEntity> lockByIdAndUserId(@Param("id") Long id, @Param("userId") String userId);

    // Lista todas as fazendas ativas do usuario com paginacao
    @Query(value = "SELECT f FROM FarmJpaEntity f WHERE f.userId = :userId", countQuery = "SELECT COUNT(f) FROM FarmJpaEntity f WHERE f.userId = :userId")
    Page<FarmJpaEntity> findAllByUserId(@Param("userId") String userId, Pageable pageable);

    // Lista fazendas ativas de um produtor com paginação (countQuery separado evita
    // JOIN desnecessário no COUNT)
    @Query(value = "SELECT f FROM FarmJpaEntity f WHERE f.producerId = :producerId AND f.userId = :userId", countQuery = "SELECT COUNT(f) FROM FarmJpaEntity f WHERE f.producerId = :producerId AND f.userId = :userId")
    Page<FarmJpaEntity> findAllByProducerIdAndUserId(@Param("producerId") Long producerId,
            @Param("userId") String userId, Pageable pageable);

    // Lista todas as fazendas ativas de um produtor (sem paginação — usado na
    // cascata de soft delete)
    @Query("SELECT f FROM FarmJpaEntity f WHERE f.producerId = :producerId AND f.userId = :userId")
    List<FarmJpaEntity> findByProducerIdAndUserId(@Param("producerId") Long producerId, @Param("userId") String userId);

    // Busca fazendas pelo nome (parcial, case-insensitive) vinculadas a um usuário
    @Query("SELECT f FROM FarmJpaEntity f WHERE f.userId = :userId AND LOWER(f.name) LIKE LOWER(CONCAT('%', :name, '%'))")
    List<FarmJpaEntity> findByNameAndUserId(@Param("name") String name, @Param("userId") String userId);

    // Ids das fazendas ativas do usuário, para o módulo de talhões filtrar por dono sem junção
    @Query("SELECT f.id FROM FarmJpaEntity f WHERE f.userId = :userId")
    List<Long> findIdsByUserId(@Param("userId") String userId);

    // Ids das fazendas ativas de um produtor, sem dono: a trava de exclusão do produtor já conferiu a posse
    @Query("SELECT f.id FROM FarmJpaEntity f WHERE f.producerId = :producerId")
    List<Long> findIdsByProducerId(@Param("producerId") Long producerId);

    // Lista todas as fazendas ativas do usuário logado (sem paginação)
    @Query("SELECT f FROM FarmJpaEntity f WHERE f.userId = :userId")
    List<FarmJpaEntity> findByUserId(@Param("userId") String userId);

    // Quantas fazendas ativas cada produtor dado tem (o @SQLRestriction da entidade já tira as inativas).
    // Produtor sem fazenda não aparece no resultado.
    @Query("SELECT new com.safralogic.backend.modules.farm.infrastructure.repository.FarmCountByProducer(f.producerId, COUNT(f)) "
            + "FROM FarmJpaEntity f WHERE f.producerId IN :producerIds GROUP BY f.producerId")
    List<FarmCountByProducer> countActiveByProducerIds(@Param("producerIds") Collection<Long> producerIds);
}
