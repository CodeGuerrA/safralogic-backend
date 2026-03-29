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
        /**
         * Lista todos os talhões ativos de uma fazenda garantindo o vínculo com o
         * usuário.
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
}
