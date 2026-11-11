package com.safralogic.backend.modules.user.infrastructure.repository.adapter;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;

import com.safralogic.backend.modules.user.application.exception.UserBusinessException;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.modules.user.fixture.UserFixture;
import com.safralogic.backend.modules.user.infrastructure.repository.UserRepository;
import com.safralogic.backend.modules.user.infrastructure.repository.mapper.UserPersistenceMapper;

/** `save` serve a criação, a desativação e a troca de papel: o código de erro não pode dizer "criação". */
class UserPersistenceAdapterTest {

    private final UserRepository repository = mock(UserRepository.class);
    private final UserPersistenceAdapter adapter = new UserPersistenceAdapter(repository,
            mock(UserPersistenceMapper.class));

    @Test
    void saveFailure_usesTheNeutralSaveCode() {
        when(repository.save(any())).thenThrow(new DataAccessResourceFailureException("banco fora"));

        assertThatThrownBy(() -> adapter.save(UserFixture.validUser())).isInstanceOf(UserBusinessException.class)
                .satisfies(ex -> org.assertj.core.api.Assertions
                        .assertThat(((UserBusinessException) ex).getUserErrorCode())
                        .isEqualTo(UserErrorCode.USER_SAVE_FAILED));
    }
}
