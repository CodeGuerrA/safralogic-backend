package com.safralogic.backend.modules.user.application.service.user;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.anyString;
import static org.mockito.Mockito.eq;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.user.application.validator.UserEmailValidator;
import com.safralogic.backend.modules.user.domain.dto.CreateUserDomainRequest;
import com.safralogic.backend.modules.user.domain.entity.User;
import com.safralogic.backend.modules.user.domain.service.NameNormalizer;
import com.safralogic.backend.modules.user.fixture.UserFixture;
import com.safralogic.backend.shared.util.StringSanitizer;

/**
 * Testes unitários para o serviço de domínio {@link UserCreationService}.
 * Valida a orquestração da criação de entidades de Usuário, incluindo a
 * normalização de nomes,
 * sanitização de strings e validação de regras de negócio como a unicidade de
 * e-mail.
 */
@ExtendWith(MockitoExtension.class)
class UserCreationServiceTest {

    @Mock
    private UsernameGeneratorAppService usernameGeneratorAppService;
    @Mock
    private StringSanitizer stringSanitizer;
    @Mock
    private NameNormalizer nameNormalizer;
    @Mock
    private UserEmailValidator userEmailValidator;

    @InjectMocks
    private UserCreationService userCreationService;

    /**
     * Valida se a entidade Usuário é instanciada corretamente com dados
     * higienizados e normalizados.
     * Garante que o fluxo de criação invoque os serviços de suporte necessários.
     */
    @Test
    @DisplayName("Deve criar a entidade User com dados normalizados")
    void should_create_user_entity_when_valid_data() {
        // Arrange
        CreateUserDomainRequest request = UserFixture.validCreateDomainRequest();
        String expectedUsername = "joao.silva";

        when(usernameGeneratorAppService.generate(anyString(), anyString())).thenReturn(expectedUsername);
        when(stringSanitizer.sanitize(anyString())).thenAnswer(invocation -> invocation.getArgument(0));
        when(nameNormalizer.toTitleCase(anyString())).thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        User result = userCreationService.create(request);

        // Assert
        assertNotNull(result);
        assertEquals(expectedUsername, result.getUsername());
        assertEquals("joao.silva@email.com", result.getEmail());
        assertEquals(request.firstName(), result.getFirstName());
        assertEquals(request.lastName(), result.getLastName());
        assertTrue(result.isActive());

        verify(userEmailValidator, times(1)).validateEmailNotExists("joao.silva@email.com");
    }
}
