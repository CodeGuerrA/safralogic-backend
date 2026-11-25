package com.safralogic.backend.modules.user.infrastructure.repository.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

import com.safralogic.backend.modules.user.domain.entity.User;
import com.safralogic.backend.modules.user.infrastructure.repository.mapper.UserPersistenceMapperImpl;

/**
 * Usuário desativado continua na tabela (e no Keycloak, desabilitado) segurando e-mail e username. As
 * validações de unicidade precisam enxergá-lo, senão o cadastro seguinte passa na checagem e quebra no
 * Keycloak ou na constraint com 500.
 */
@DataJpaTest
@Import({ UserPersistenceAdapter.class, UserQueryAdapter.class, UserExistenceAdapter.class,
        UserPersistenceMapperImpl.class })
class DeactivatedUserKeepsIdentityTest {

    @Autowired
    private UserPersistenceAdapter persistence;
    @Autowired
    private UserExistenceAdapter existence;
    @Autowired
    private UserQueryAdapter query;
    @Autowired
    private EntityManager entityManager;

    @BeforeEach
    void deactivatedUserExists() {
        User user = User.builder().keycloakId("kc-inactive").username("joao.silva").email("joao@fazenda.com")
                .firstName("Joao").lastName("Silva").active(true).build();
        persistence.save(user);
        user.deactivate();
        persistence.save(user);
        entityManager.flush();
        entityManager.clear();
    }

    @Test
    void emailOfDeactivatedUserCountsAsTaken_inAnyCase() {
        assertThat(existence.existsByEmail("joao@fazenda.com")).isTrue();
        assertThat(existence.existsByEmail("Joao@Fazenda.com")).isTrue();
        assertThat(existence.existsByEmail("outro@fazenda.com")).isFalse();
    }

    @Test
    void usernameOfDeactivatedUserCountsAsTaken() {
        assertThat(existence.existsByUsername("joao.silva")).isTrue();
        assertThat(existence.existsByUsername("maria.silva")).isFalse();
    }

    @Test
    void usernameGeneratorSeesTheDeactivatedUsername() {
        assertThat(query.findUsernamesByBaseUsername("joao.silva")).containsExactly("joao.silva");
        assertThat(query.findUsernamesByBaseUsername("maria.silva")).isEmpty();
    }
}
