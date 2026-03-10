package com.safralogic.backend.modules.farm.infrastructure.repository;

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

    /**
     * Lista todas as fazendas ativas de um produtor com paginação.
     * O @SQLRestriction da entidade filtra inativos automaticamente.
     *
     * countQuery separado evita joins desnecessários no COUNT do Hibernate.
     *
     * @param producerId ID do produtor (parâmetro nomeado — previne SQL Injection)
     * @param pageable   parâmetros de paginação e ordenação
     * @return página de fazendas ativas do produtor
     */
    @Query("SELECT f FROM FarmJpaEntity f WHERE f.id = :id AND f.userId = :userId")
    java.util.Optional<FarmJpaEntity> findByIdAndUserId(@Param("id") Long id, @Param("userId") String userId);

    @Query(value = "SELECT f FROM FarmJpaEntity f WHERE f.producer.id = :producerId AND f.userId = :userId", countQuery = "SELECT COUNT(f) FROM FarmJpaEntity f WHERE f.producer.id = :producerId AND f.userId = :userId")
    Page<FarmJpaEntity> findAllByProducerIdAndUserId(@Param("producerId") Long producerId,
            @Param("userId") String userId, Pageable pageable);

    @Query("SELECT f FROM FarmJpaEntity f WHERE f.producer.id = :producerId AND f.userId = :userId")
    List<FarmJpaEntity> findByProducerIdAndUserId(@Param("producerId") Long producerId, @Param("userId") String userId);
}
