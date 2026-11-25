package com.safralogic.backend.modules.user.infrastructure.repository.adapter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

import com.safralogic.backend.modules.user.domain.entity.User;
import com.safralogic.backend.modules.user.fixture.UserFixture;
import com.safralogic.backend.modules.user.infrastructure.repository.mapper.UserPersistenceMapperImpl;

/**
 * Testes de integração para a camada de infraestrutura de usuários.
 * Valida a persistência e recuperação de dados utilizando
 * {@link UserPersistenceAdapter}
 * e {@link UserQueryAdapter} em um ambiente de banco de dados em memória (H2).
 * Garante que os mapeamentos JPA e as operações de repositório estejam
 * operantes.
 */
@DataJpaTest
@Import({ com.safralogic.backend.SafraLogicBackendApplication.class, UserPersistenceAdapter.class,
        UserQueryAdapter.class, UserPersistenceMapperImpl.class })
class UserInfrastructureIntegrationTest {

    @Autowired
    private UserPersistenceAdapter persistenceAdapter;

    @Autowired
    private UserQueryAdapter queryAdapter;

    @Autowired
    private EntityManager entityManager;

    /**
     * Valida o fluxo completo de persistência física e recuperação de um usuário.
     * Utiliza o EntityManager para garantir que as alterações sejam sincronizadas
     * com o banco H2.
     */
    @Test
    @DisplayName("Deve salvar e recuperar um usuario no H2 com sucesso")
    void should_save_and_retrieve_user_successfully() {
        // Arrange
        User user = UserFixture.validUser();

        // Act
        persistenceAdapter.save(user);

        entityManager.flush();
        entityManager.clear();

        Optional<User> found = queryAdapter.findByKeycloakId(user.getKeycloakId());

        // Assert
        assertTrue(found.isPresent());
        assertEquals(user.getEmail(), found.get().getEmail());
        assertEquals(user.getKeycloakId(), found.get().getKeycloakId());
    }

    /**
     * Garante que a atualização parcial (apenas e-mail) de um usuário seja
     * refletida
     * corretamente no banco de dados através dos adaptadores de infraestrutura.
     */
    @Test
    @DisplayName("Deve atualizar email de um usuario no H2")
    void should_update_user_email() {
        // Arrange
        User user = UserFixture.validUser();
        persistenceAdapter.save(user);

        entityManager.flush();
        entityManager.clear();

        String newEmail = "novo.email@email.com";

        // O fluxo real lê o usuário (fica no cache da transação) antes de trocar o e-mail e relê depois, sem
        // limpar o cache à mão: o e-mail novo tem de aparecer nessa releitura.
        queryAdapter.findByKeycloakId(user.getKeycloakId());

        // Act
        persistenceAdapter.updateEmail(user.getKeycloakId(), newEmail);

        Optional<User> found = queryAdapter.findByKeycloakId(user.getKeycloakId());

        // Assert
        assertTrue(found.isPresent());
        assertEquals(newEmail, found.get().getEmail());
    }

    /**
     * O realm aceita login por e-mail (loginWithEmailAllowed) e por usuário em
     * qualquer caixa: o id do primeiro acesso tem de sair dos dois jeitos.
     */
    /**
     * Sem isto, quem digita o e-mail com outra caixa recebe 200 em forgot-password
     * e o código nunca é enviado.
     */
    @Test
    @DisplayName("Deve achar o usuario pelo e-mail, sem diferenciar maiusculas nem espacos")
    void should_find_user_by_email_ignoring_case() {
        User user = UserFixture.validUser();
        persistenceAdapter.save(user);
        entityManager.flush();
        entityManager.clear();

        assertEquals(user.getKeycloakId(),
                queryAdapter.findByEmail(" JOAO.SILVA@Email.com ").orElseThrow().getKeycloakId());
    }

    @Test
    @DisplayName("Deve achar o id por usuario ou e-mail, sem diferenciar maiusculas")
    void should_find_id_by_username_or_email_ignoring_case() {
        User user = UserFixture.validUser();
        persistenceAdapter.save(user);
        entityManager.flush();
        entityManager.clear();

        assertEquals(user.getKeycloakId(), queryAdapter.findIdByLogin("joao.silva"));
        assertEquals(user.getKeycloakId(), queryAdapter.findIdByLogin("Joao.Silva"));
        assertEquals(user.getKeycloakId(), queryAdapter.findIdByLogin("joao.silva@email.com"));
        assertEquals(user.getKeycloakId(), queryAdapter.findIdByLogin(" JOAO.SILVA@Email.com "));
        assertNull(queryAdapter.findIdByLogin("outra.pessoa@email.com"));
    }
}
