package com.safralogic.backend.modules.user.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.shared.exception.BusinessException;

/**
 * 401 com código estável REMOTE_WIPE_REQUESTED: o dono pediu a limpeza remota depois de este refresh
 * token ter sido emitido. O app apaga os dados locais ao receber este código; login novo emite token
 * mais novo e segue normal.
 */
public class RemoteWipeRequestedException extends BusinessException {

    public static final String PUBLIC_CODE = "REMOTE_WIPE_REQUESTED";
    public static final String MESSAGE_KEY = "user.remote-wipe-requested";

    public RemoteWipeRequestedException() {
        super(MESSAGE_KEY, "Limpeza remota solicitada para esta conta", HttpStatus.UNAUTHORIZED);
    }

    @Override
    public String getPublicCode() {
        return PUBLIC_CODE;
    }
}
