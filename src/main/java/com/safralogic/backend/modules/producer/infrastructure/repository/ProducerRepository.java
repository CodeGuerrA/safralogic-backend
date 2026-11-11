package com.safralogic.backend.modules.producer.infrastructure.repository;

import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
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
     * Lista produtores ativos do usuário com paginação.
     * Filtro de inativos é automático via @SQLRestriction.
     */
    @Query(value = "SELECT p FROM ProducerJpaEntity p WHERE p.userId = :userId", countQuery = "SELECT COUNT(p) FROM ProducerJpaEntity p WHERE p.userId = :userId")
    Page<ProducerJpaEntity> findAllProducers(@Param("userId") String userId, @NonNull Pageable pageable);

    // Busca paginada por nome (prefixo, case-insensitive).
    // Busca por documento foi removida: o campo é armazenado como hash HMAC-SHA256
    // e não suporta pesquisa por prefixo/substring.
    @Query(value = "SELECT p FROM ProducerJpaEntity p WHERE p.userId = :userId AND " +
            "LOWER(p.name) LIKE LOWER(CONCAT(:query, '%'))",
            countQuery = "SELECT COUNT(p) FROM ProducerJpaEntity p WHERE p.userId = :userId AND " +
                    "LOWER(p.name) LIKE LOWER(CONCAT(:query, '%'))")
    Page<ProducerJpaEntity> search(@Param("userId") String userId, @Param("query") String query, Pageable pageable);

    // Busca um produtor pelo ID garantindo que pertence ao usuário (isolamento de
    // dados)
    @Query("SELECT p FROM ProducerJpaEntity p WHERE p.id = :id AND p.userId = :userId")
    Optional<ProducerJpaEntity> findByIdAndUserId(@Param("id") Long id, @Param("userId") String userId);

    /** Só produtores ativos (@SQLRestriction); sempre restrita ao usuário que enviou. */
    Optional<ProducerJpaEntity> findByUserIdAndClientRequestId(String userId, UUID clientRequestId);

    /** Trava a linha até o fim da transação: o If-Match e a gravação não deixam outro PUT passar no meio. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM ProducerJpaEntity p WHERE p.id = :id AND p.userId = :userId")
    Optional<ProducerJpaEntity> lockByIdAndUserId(@Param("id") Long id, @Param("userId") String userId);

    // Lista todos os produtores ativos do usuário (sem paginação — usado na cascata
    // de soft delete)
    @Query("SELECT p FROM ProducerJpaEntity p WHERE p.userId = :userId")
    List<ProducerJpaEntity> findByUserId(@Param("userId") String userId);

    /**
     * Busca produtores pelo nome (case-insensitive).
     */
    @Query("SELECT p FROM ProducerJpaEntity p WHERE p.userId = :userId AND LOWER(p.name) LIKE LOWER(CONCAT('%', :name, '%'))")
    List<ProducerJpaEntity> findByName(@Param("userId") String userId, @Param("name") String name);

    // Verifica se o email já existe NA CARTEIRA DO DONO entre os produtores ATIVOS: produtor excluído
    // (active=false) não segura o e-mail. Espelha o índice único parcial uk_producers_user_email_active
    // (docs/sql/2026-11-producer-unique-among-active.sql). Nativa porque o filtro é escrito aqui, à vista.
    @Query(value = "SELECT EXISTS (SELECT 1 FROM producers WHERE user_id = :userId AND email = :email AND active = true)", nativeQuery = true)
    boolean existsByEmailAndUserId(@Param("email") String email, @Param("userId") String userId);

    // Verifica se o documento já existe NA CARTEIRA DO DONO entre os ATIVOS. Mesma razão do e-mail
    // (índice uk_producers_user_document_active).
    @Query(value = "SELECT EXISTS (SELECT 1 FROM producers WHERE user_id = :userId AND document = :document AND active = true)", nativeQuery = true)
    boolean existsByDocumentAndUserId(@Param("document") String document, @Param("userId") String userId);
}
