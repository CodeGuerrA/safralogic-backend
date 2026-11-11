package com.safralogic.backend.modules.user.application.exception;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;

/** Falha técnica (banco) é erro do servidor, não do cliente: 500, nunca 400. */
class UserBusinessExceptionStatusTest {

    @Test
    void databaseReadFailure_isAServerError() {
        assertThat(new UserBusinessException(UserErrorCode.USER_READ_FAILED, "banco", null).getHttpStatus())
                .isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
    }

    @Test
    void databaseSaveFailure_isAServerError() {
        assertThat(new UserBusinessException(UserErrorCode.USER_SAVE_FAILED, "banco", null).getHttpStatus())
                .isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
    }

    @Test
    void validationErrors_stayClientErrors() {
        assertThat(new UserBusinessException(UserErrorCode.EMAIL_UNCHANGED, "igual", null).getHttpStatus())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }
}
