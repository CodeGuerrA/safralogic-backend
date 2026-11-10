package com.safralogic.backend.modules.agrilibrary.infrastructure.repository;

import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import java.util.UUID;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.safralogic.backend.modules.agrilibrary.domain.enums.AgriculturalLibraryType;
import com.safralogic.backend.modules.agrilibrary.infrastructure.repository.entity.AgriculturalLibraryJpaEntity;

public interface AgriculturalLibraryRepository extends JpaRepository<AgriculturalLibraryJpaEntity, Long> {

        // Busca uma biblioteca pelo ID garantindo que pertence ao usuário (isolamento
        // de dados)
        @Query("SELECT a FROM AgriculturalLibraryJpaEntity a WHERE a.id = :id AND a.userId = :userId")
        Optional<AgriculturalLibraryJpaEntity> findByIdAndUserId(@Param("id") Long id, @Param("userId") String userId);

        /** Só itens ativos (@SQLRestriction); sempre restrita ao usuário que enviou. */
        Optional<AgriculturalLibraryJpaEntity> findByUserIdAndClientRequestId(String userId, UUID clientRequestId);

        /** Trava a linha até o fim da transação: o If-Match e a gravação não deixam outro PUT passar no meio. */
        @Lock(LockModeType.PESSIMISTIC_WRITE)
        @Query("SELECT a FROM AgriculturalLibraryJpaEntity a WHERE a.id = :id AND a.userId = :userId")
        Optional<AgriculturalLibraryJpaEntity> lockByIdAndUserId(@Param("id") Long id, @Param("userId") String userId);

        // Lista todas as bibliotecas ativas do usuário (sem paginação — usado na
        // cascata de soft delete)
        List<AgriculturalLibraryJpaEntity> findByUserId(String userId);

        // Busca paginada com filtros opcionais por tipo e nome (type e name nulos = sem
        // filtro)
        // CAST(:name AS String) força VARCHAR no PostgreSQL — sem ele o driver JDBC
        // infere bytea
        // quando o parâmetro é null, causando "function lower(bytea) does not exist".
        @Query("SELECT a FROM AgriculturalLibraryJpaEntity a WHERE a.userId = :userId " +
                        "AND (:type IS NULL OR a.type = :type) " +
                        "AND (CAST(:name AS String) IS NULL OR LOWER(a.name) LIKE LOWER(CONCAT('%', CAST(:name AS String), '%')))")
        Page<AgriculturalLibraryJpaEntity> search(
                        @Param("userId") String userId,
                        @Param("type") AgriculturalLibraryType type,
                        @Param("name") String name,
                        Pageable pageable);

        /**
         * Recupera o ID de um item da biblioteca agrícola buscando pelo seu nome exato.
         * Garante o isolamento de dados validando o userId.
         *
         * @param name   O nome do item a ser buscado.
         * @param userId O ID do usuário dono do dado.
         * @return Um Optional contendo o ID se encontrado.
         */
        @Query("SELECT a.id FROM AgriculturalLibraryJpaEntity a WHERE a.name = :name AND a.userId = :userId")
        Optional<Long> findIdByNameAndUserId(@Param("name") String name, @Param("userId") String userId);

        /** Só itens ativos (@SQLRestriction), do usuário, sem diferenciar maiúsculas. */
        boolean existsByUserIdAndNameIgnoreCase(String userId, String name);

        boolean existsByUserIdAndNameIgnoreCaseAndIdNot(String userId, String name, Long id);

        @Query("SELECT a FROM AgriculturalLibraryJpaEntity a WHERE a.name = :name AND a.userId = :userId")
        Optional<AgriculturalLibraryJpaEntity> findByNameAndUserId(@Param("name") String name, @Param("userId") String userId);

}
