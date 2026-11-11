package com.safralogic.backend.modules.user.application.service.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.user.application.exception.UserBusinessException;
import com.safralogic.backend.modules.user.application.validator.UserEmailValidator;
import com.safralogic.backend.modules.user.application.validator.UsernameGeneratorValidator;
import com.safralogic.backend.modules.user.domain.dto.CreateUserDomainRequest;
import com.safralogic.backend.modules.user.domain.entity.User;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.modules.user.domain.port.persistence.UserExistencePort;
import com.safralogic.backend.modules.user.domain.port.persistence.UserFindPort;
import com.safralogic.backend.modules.user.domain.service.UsernameGenerator;
import com.safralogic.backend.shared.util.StringSanitizer;

/**
 * Criação da entidade com as peças reais (validador de e-mail, sanitizador e gerador de username); só as
 * portas de banco são dublês. O e-mail sai aparado e em minúsculas, o nome fica como foi digitado e o
 * username é sanitizado e único.
 */
class UserCreationServiceTest {

    private final UserExistencePort existence = mock(UserExistencePort.class);
    private final UserFindPort find = mock(UserFindPort.class);
    private final UserCreationService service = new UserCreationService(
            new UsernameGeneratorAppService(find, new StringSanitizer(), new UsernameGenerator(),
                    new UsernameGeneratorValidator()),
            new UserEmailValidator(existence));

    @Test
    void email_isTrimmedAndLowercased_andTheNameAndUsernameAreBuilt() {
        when(find.findUsernamesByBaseUsername("joao.silva")).thenReturn(List.of());

        User result = service.create(new CreateUserDomainRequest("  Joao.Silva@Email.COM ", "Joao", "Silva"));

        assertThat(result.getEmail()).isEqualTo("joao.silva@email.com");
        assertThat(result.getUsername()).isEqualTo("joao.silva");
        assertThat(result.getFirstName()).isEqualTo("Joao");
        assertThat(result.getLastName()).isEqualTo("Silva");
        assertThat(result.isActive()).isTrue();
    }

    /** O nome é o que a pessoa digitou (aparado); só o username é sanitizado. */
    @Test
    void name_keepsAccentsSpacesAndCase_onlyTheUsernameIsSanitized() {
        when(find.findUsernamesByBaseUsername("joaopedro.dasilvasouza")).thenReturn(List.of());

        User result = service.create(new CreateUserDomainRequest("ana@email.com", "  João Pedro ", "da Silva-Souza"));

        assertThat(result.getFirstName()).isEqualTo("João Pedro");
        assertThat(result.getLastName()).isEqualTo("da Silva-Souza");
        assertThat(result.getUsername()).isEqualTo("joaopedro.dasilvasouza");
    }

    @Test
    void usernameAlreadyTaken_getsTheNextNumber() {
        when(find.findUsernamesByBaseUsername("joao.silva")).thenReturn(List.of("joao.silva", "joao.silva2"));

        User result = service.create(new CreateUserDomainRequest("joao@email.com", "João", "Silva"));

        assertThat(result.getUsername()).isEqualTo("joao.silva3");
    }

    @Test
    void emailAlreadyRegistered_isRefused_beforeAnyUsernameIsGenerated() {
        when(existence.existsByEmail("joao.silva@email.com")).thenReturn(true);

        assertThatThrownBy(() -> service.create(new CreateUserDomainRequest("joao.silva@email.com", "Joao", "Silva")))
                .isInstanceOfSatisfying(UserBusinessException.class,
                        e -> assertThat(e.getUserErrorCode()).isEqualTo(UserErrorCode.EMAIL_ALREADY_EXISTS));

        verify(find, never()).findUsernamesByBaseUsername(any());
    }

    /* A consulta compara sem diferenciar maiúsculas, mas não apara: o espaço em volta escondia a duplicata. */
    @Test
    void create_registeredEmailTypedWithSpacesAndCapitals_isRefused() {
        when(existence.existsByEmail("joao.silva@email.com")).thenReturn(true);

        assertThatThrownBy(
                () -> service.create(new CreateUserDomainRequest("  Joao.Silva@Email.COM ", "Joao", "Silva")))
                .isInstanceOfSatisfying(UserBusinessException.class,
                        e -> assertThat(e.getUserErrorCode()).isEqualTo(UserErrorCode.EMAIL_ALREADY_EXISTS));
    }
}
