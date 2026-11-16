package com.safralogic.backend.modules.alert.infrastructure.repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.safralogic.backend.modules.alert.infrastructure.repository.entity.AlertJpaEntity;

public interface AlertRepository extends JpaRepository<AlertJpaEntity, Long> {

    boolean existsByUserIdAndDedupeKey(String userId, String dedupeKey);

    /** O dono entra na consulta: o alerta de outro usuário é indistinguível de um que não existe. */
    Optional<AlertJpaEntity> findByIdAndUserId(Long id, String userId);

    @Query("SELECT a FROM AlertJpaEntity a WHERE a.userId = :userId AND a.resolvedAt IS NULL")
    List<AlertJpaEntity> findOpenByUserId(@Param("userId") String userId);

    /** Abertos do sistema por id crescente, a partir de um id: a rotina diária anda por páginas (keyset). */
    @Query("SELECT a FROM AlertJpaEntity a WHERE a.resolvedAt IS NULL AND a.id > :afterId ORDER BY a.id")
    List<AlertJpaEntity> findOpenAfterId(@Param("afterId") long afterId, Pageable pageable);

    /** Não lidos primeiro, depois os mais recentes; sem {@code includeResolved}, só os abertos. */
    @Query(value = """
            SELECT a FROM AlertJpaEntity a
            WHERE a.userId = :userId AND (:includeResolved = true OR a.resolvedAt IS NULL)
            ORDER BY CASE WHEN a.readAt IS NULL THEN 0 ELSE 1 END, a.createdAt DESC, a.id DESC
            """, countQuery = """
            SELECT COUNT(a) FROM AlertJpaEntity a
            WHERE a.userId = :userId AND (:includeResolved = true OR a.resolvedAt IS NULL)
            """)
    Page<AlertJpaEntity> findPageByUserId(@Param("userId") String userId,
            @Param("includeResolved") boolean includeResolved, Pageable pageable);

    @Query("SELECT COUNT(a) FROM AlertJpaEntity a WHERE a.userId = :userId AND a.resolvedAt IS NULL AND a.readAt IS NULL")
    long countUnread(@Param("userId") String userId);

    /** Só a coluna, só do dono e só se ainda não foi lido: não regrava a linha nem pisa numa resolução concorrente. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE AlertJpaEntity a SET a.readAt = :now WHERE a.id = :id AND a.userId = :userId AND a.readAt IS NULL")
    int markRead(@Param("id") Long id, @Param("userId") String userId, @Param("now") LocalDateTime now);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE AlertJpaEntity a SET a.readAt = :now WHERE a.userId = :userId AND a.readAt IS NULL")
    int markAllRead(@Param("userId") String userId, @Param("now") LocalDateTime now);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE AlertJpaEntity a SET a.resolvedAt = :now WHERE a.id IN :ids AND a.resolvedAt IS NULL")
    int resolveAll(@Param("ids") Collection<Long> ids, @Param("now") LocalDateTime now);
}
