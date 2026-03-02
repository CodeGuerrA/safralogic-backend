package com.safralogic.backend.modules.farm.infrastructure.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.safralogic.backend.modules.farm.infrastructure.repository.entity.FarmJpaEntity;

/**
 * Repositório JPA para a entidade FarmJpaEntity.
 *
 * SEGURANÇA: Todas as queries utilizam parâmetros nomeados (@Param) ou Derived
 * Queries
 * do Spring Data, que são tratadas como PreparedStatements, prevenindo SQL
 * Injection.
 * Nenhum valor é concatenado diretamente nas queries.
 *
 * SOFT DELETE: A @SQLRestriction("active = true") na entidade FarmJpaEntity
 * garante
 * que apenas fazendas ativas são retornadas automaticamente em todas as
 * queries.
 */
@Repository
public interface FarmRepository extends JpaRepository<FarmJpaEntity, Long> {

    /**
     * Lista todas as fazendas ativas de um produtor (paginado).
     * A @SQLRestriction filtra automaticamente registros com active=false.
     *
     * @param producerId ID do produtor
     * @param pageable   parâmetros de paginação
     * @return página de fazendas ativas do produtor
     */
    Page<FarmJpaEntity> findAllByProducerId(Long producerId, Pageable pageable);
}
