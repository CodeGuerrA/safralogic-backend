package com.safralogic.backend.modules.user.api.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.eq;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.safralogic.backend.modules.user.api.dto.request.CreateUserRequest;
import com.safralogic.backend.modules.user.api.dto.response.UserResponse;
import com.safralogic.backend.modules.user.api.mapper.UserMapper;
import com.safralogic.backend.modules.user.application.facade.UserModuleFacade;
import com.safralogic.backend.modules.user.domain.entity.User;
import com.safralogic.backend.modules.user.fixture.UserFixture;

/**
 * Testes unitários para o controlador {@link UserController}.
 * Valida os endpoints da API de Usuários, garantindo o correto tratamento de
 * requisições,
 * o mapeamento adequado de DTOs e a interação esperada com a fachada do módulo.
 */
@ExtendWith(MockitoExtension.class)
class UserControllerTest {

    @Mock
    private UserModuleFacade facade;

    @Mock
    private UserMapper mapper;

    @InjectMocks
    private UserController controller;

    /**
     * Valida a criação de um novo usuário através do endpoint correspondente.
     * Verifica se o controlador retorna o status HTTP 201 (Created) e o corpo da
     * resposta
     * contém os dados esperados após a persistência bem-sucedida.
     */
    @Test
    @DisplayName("Deve retornar 201 ao criar um usuario valido")
    void should_return_201_when_creating_valid_user() {
        // Arrange
        CreateUserRequest request = UserFixture.validCreateRequest();
        User user = UserFixture.validUser();
        UserResponse response = UserFixture.validResponse();

        when(facade.createUser(any())).thenReturn(user);
        when(mapper.toResponse(any())).thenReturn(response);

        // Act
        ResponseEntity<UserResponse> result = controller.createUser(request);

        // Assert
        assertEquals(HttpStatus.CREATED, result.getStatusCode());
        assertNotNull(result.getBody());
        assertEquals(response.email(), java.util.Objects.requireNonNull(result.getBody()).email());
        verify(facade, times(1)).createUser(any());
    }

    /**
     * Valida a exclusão de um usuário através do endpoint correspondente.
     * Garante que o controlador retorne o status HTTP 204 (No Content) e acione
     * corretamente a exclusão na fachada do módulo.
     */
    @Test
    @DisplayName("Deve retornar 204 ao deletar usuario")
    void should_return_204_when_deleting_user() {
        // Arrange
        String id = "uuid-keycloak-123";

        // Act
        ResponseEntity<Void> result = controller.deleteUser(id);

        // Assert
        assertEquals(HttpStatus.NO_CONTENT, result.getStatusCode());
        verify(facade, times(1)).deleteUser(id);
    }
}
