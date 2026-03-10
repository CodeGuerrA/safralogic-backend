package com.safralogic.backend.modules.field.infrastructure.repository;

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
 * SOFT DELETE: O @SQLRestriction("active = true") na entidade FieldJpaEntity
 * garante que apenas talhões ativos são retornados automaticamente em todas as
 * queries, sem necessidade de filtrar manualmente no JPQL.
 */
@Repository
public interface FieldRepository extends JpaRepository<FieldJpaEntity, Long> {

    /**
     * Busca um talhão pelo seu ID e pelo ID da fazenda à qual pertence.
     * Garante que não é possível acessar um talhão de outra fazenda.
     *
     * @param id     ID do talhão (parâmetro nomeado — previne SQL Injection)
     * @param farmId ID da fazenda (parâmetro nomeado — previne SQL Injection)
     * @return Optional com o talhão, se encontrado e ativo
     */
    @Query("SELECT fi FROM FieldJpaEntity fi WHERE fi.id = :id AND fi.farm.id = :farmId")
    Optional<FieldJpaEntity> findByIdAndFarmId(@Param("id") Long id, @Param("farmId") Long farmId);

    /**
     * Lista todos os talhões ativos de uma fazenda com paginação.
     *
     * ENTENDENDO A QUERY E SEGURANÇA:
     * - "SELECT fi FROM FieldJpaEntity fi": Busca a entidade Java (FieldJpaEntity)
     * e dá a ela o alias 'fi', não acessando a tabela do banco diretamente.
     * - "WHERE fi.farm.id = :farmId": Filtra pelo ID da fazenda relacionada. O
     * ':farmId'
     * é um parâmetro nomeado (injetado via @Param), o que passa o valor como um
     * PreparedStatement para o banco, prevenindo totalmente SQL Injection.
     * - O @SQLRestriction("active = true") na classe da entidade injeta
     * silenciosamente
     * este filtro no final da query. Por isso não precisamos escrever "AND
     * fi.active = true".
     *
     * PERFORMANCE (countQuery):
     * - O countQuery separado é executado para saber o Total de registros (para a
     * Paginação).
     * - Escrevê-lo na mão (fazendo um SELECT COUNT simples) evita que o Hibernate
     * tente
     * adivinhar a query de contagem e acabe fazendo JOINs pesados e desnecessários.
     *
     * @param farmId   ID da fazenda (parâmetro nomeado — previne SQL Injection)
     * @param pageable parâmetros de paginação e ordenação
     * @return página de talhões ativos da fazenda
     */
    @Query(value = "SELECT fi FROM FieldJpaEntity fi WHERE fi.farm.id = :farmId", countQuery = "SELECT COUNT(fi) FROM FieldJpaEntity fi WHERE fi.farm.id = :farmId")
    Page<FieldJpaEntity> findAllByFarmId(@Param("farmId") Long farmId, Pageable pageable);

    @Query("SELECT fi FROM FieldJpaEntity fi WHERE fi.farm.id = :farmId")
    List<FieldJpaEntity> findByFarmId(@Param("farmId") Long farmId);
}
