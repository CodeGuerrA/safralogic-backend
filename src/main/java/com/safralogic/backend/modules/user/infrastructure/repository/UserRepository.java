package com.safralogic.backend.modules.user.infrastructure.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.safralogic.backend.modules.user.infrastructure.repository.entity.UserJpaEntity;

/**
 * Repositório JPA para a entidade UserJpaEntity.
 *
 * SEGURANÇA: Todas as queries utilizam parâmetros nomeados (@Param) que são
 * tratados como bind parameters pelo Spring Data JPA, prevenindo SQL Injection.
 * Os valores nunca são concatenados diretamente nas queries.
 *
 * SOFT DELETE: deleteByEmail foi removido pois realizava hard delete (apagava o
 * registro
 * fisicamente do banco), o que é inconsistente com a estratégia de soft delete
 * do sistema.
 * Para desativar um usuário, use o fluxo: user.deactivate() →
 * UserSavePort.save().
 */
@Repository
public interface UserRepository extends JpaRepository<UserJpaEntity, String> {

    /**
     * Verifica se algum usuário, ativo ou desativado, usa o e-mail (sem diferenciar maiúsculas). Nativa
     * de propósito: o @SQLRestriction da entidade esconderia o desativado, que continua segurando o
     * e-mail (coluna única) e o usuário no Keycloak.
     */
    @Query(value = "SELECT EXISTS (SELECT 1 FROM users WHERE LOWER(user_email) = LOWER(:email))", nativeQuery = true)
    boolean existsByEmailIncludingInactive(@Param("email") String email);

    /** Idem para o username, que no Keycloak também é único mesmo com o usuário desabilitado. */
    @Query(value = "SELECT EXISTS (SELECT 1 FROM users WHERE user_name = :username)", nativeQuery = true)
    boolean existsByUsernameIncludingInactive(@Param("username") String username);

    /**
     * Busca usuário pelo email.
     * Seguro: Spring Data gera PreparedStatement automaticamente.
     */
    Optional<UserJpaEntity> findByEmail(String email);

    /**
     * Busca por e-mail em qualquer caixa. E-mail digitado à mão não pode depender de
     * maiúsculas. O mais antigo vence se houver dois iguais fora da caixa.
     */
    Optional<UserJpaEntity> findFirstByEmailIgnoreCaseOrderByCreatedAtAsc(String email);

    /**
     * Busca um usuário pelo ID ignorando o filtro @SQLRestriction("active = true").
     * Necessário para reativar usuários inativos (soft delete).
     */
    @Query(value = "SELECT * FROM users WHERE user_keycloak_id = :id", nativeQuery = true)
    Optional<UserJpaEntity> findByIdIncludingInactive(@Param("id") String id);

    /**
     * Atualiza o email do usuário.
     * Seguro: JPQL com parâmetros nomeados (bind parameters).
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE UserJpaEntity u SET u.email = :email WHERE u.keycloakId = :id")
    void updateEmail(@Param("id") String id, @Param("email") String email);

    /**
     * Busca usernames (inclusive de desativados, que seguem ocupando o nome no Keycloak) que
     * correspondem ao padrão baseUsername ou baseUsername + sufixo.
     *
     * Seguro: SQL nativo com parâmetros nomeados. O valor de baseUsername é tratado
     * como bind parameter, não é concatenado na query SQL final.
     *
     * Nota: O baseUsername já é sanitizado pelo StringSanitizer antes de chegar
     * aqui,
     * removendo caracteres especiais como % e _ que poderiam afetar o LIKE.
     */
    @Query(value = "SELECT user_name FROM users WHERE user_name = :baseUsername OR user_name LIKE CONCAT(:baseUsername, '%')",
            nativeQuery = true)
    List<String> findUsernamesByBaseUsernameIncludingInactive(@Param("baseUsername") String baseUsername);

    // Retorna o keycloakId pelo login digitado: o realm aceita usuário ou e-mail
    // (loginWithEmailAllowed), em qualquer caixa. Parametrizada, sem concatenação.
    @Query("SELECT u.keycloakId FROM UserJpaEntity u WHERE LOWER(u.username) = LOWER(:login) OR LOWER(u.email) = LOWER(:login)")
    String findIdByLogin(@Param("login") String login);
}
