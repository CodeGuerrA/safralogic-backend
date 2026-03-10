package com.safralogic.backend.modules.producer.infrastructure.repository;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Repository;

import com.safralogic.backend.modules.producer.infrastructure.repository.entity.ProducerJpaEntity;

/**
 * Repositório JPA para a entidade ProducerJpaEntity.
 *
 * SEGURANÇA: Todas as queries utilizam JPQL com parâmetros nomeados (@Param),
 * gerados como PreparedStatements pelo Hibernate. Nenhum valor é concatenado
 * diretamente nas queries, eliminando o risco de SQL Injection.
 *
 * SOFT DELETE: O @SQLRestriction("active = true") na entidade adiciona
 * automaticamente o filtro de registros ativos em nível de SQL, sem necessidade
 * de repeti-lo manualmente nas queries JPQL.
 */
@Repository
public interface ProducerRepository extends JpaRepository<ProducerJpaEntity, Long> {

    /**
     * Lista todos os produtores ativos com paginação.
     * O @SQLRestriction da entidade filtra inativos automaticamente.
     *
     * countQuery separado evita joins desnecessários no COUNT do Hibernate.
     *
     * @param pageable parâmetros de paginação e ordenação
     * @return página de produtores ativos
     */
    @Query(value = "SELECT p FROM ProducerJpaEntity p WHERE p.userId = :userId", countQuery = "SELECT COUNT(p) FROM ProducerJpaEntity p WHERE p.userId = :userId")
    Page<ProducerJpaEntity> findAllProducers(@Param("userId") String userId, @NonNull Pageable pageable);

    @Query(value = "SELECT p FROM ProducerJpaEntity p WHERE p.userId = :userId AND (" +
            "LOWER(p.name) LIKE LOWER(CONCAT(:query, '%')) OR " +
            "p.document LIKE CONCAT(:query, '%'))", countQuery = "SELECT COUNT(p) FROM ProducerJpaEntity p WHERE p.userId = :userId AND ("
                    +
                    "LOWER(p.name) LIKE LOWER(CONCAT(:query, '%')) OR " +
                    "p.document LIKE CONCAT(:query, '%'))")
    Page<ProducerJpaEntity> search(@Param("userId") String userId, @Param("query") String query, Pageable pageable);

    @Query("SELECT p FROM ProducerJpaEntity p WHERE p.id = :id AND p.userId = :userId")
    java.util.Optional<ProducerJpaEntity> findByIdAndUserId(@Param("id") Long id, @Param("userId") String userId);

    @Query("SELECT p FROM ProducerJpaEntity p WHERE p.userId = :userId")
    List<ProducerJpaEntity> findByUserId(@Param("userId") String userId);
}
