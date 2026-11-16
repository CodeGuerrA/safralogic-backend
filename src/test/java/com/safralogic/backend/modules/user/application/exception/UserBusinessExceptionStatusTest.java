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

    @Test
    void emailChangeErrors_areClientErrors_withAStableCodeForTheScreen() {
        UserBusinessException wrongPassword = new UserBusinessException(
                UserErrorCode.EMAIL_CHANGE_WRONG_PASSWORD, "senha", null);
        UserBusinessException badLink = new UserBusinessException(
                UserErrorCode.EMAIL_CHANGE_TOKEN_INVALID, "link", null);

        // 400, não 401: o 401 faria o portal achar que a sessão acabou
        assertThat(wrongPassword.getHttpStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(badLink.getHttpStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(wrongPassword.getPublicCode()).isEqualTo("EMAIL_CHANGE_WRONG_PASSWORD");
        assertThat(badLink.getPublicCode()).isEqualTo("EMAIL_CHANGE_TOKEN_INVALID");
        // A tela diz "Este já é o e-mail da conta." pelo código, não pelo texto
        assertThat(new UserBusinessException(UserErrorCode.EMAIL_UNCHANGED, "x", null).getPublicCode())
                .isEqualTo("EMAIL_UNCHANGED");
        assertThat(new UserBusinessException(UserErrorCode.EMAIL_ALREADY_EXISTS, "x", null).getPublicCode()).isNull();
    }
}
