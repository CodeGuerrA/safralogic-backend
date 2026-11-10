package com.safralogic.backend.modules.agrilibrary.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.agrilibrary.domain.enums.AgriLibraryErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;

import lombok.Getter;

/**
 * Exceção unificada para regras de negócio e falhas técnicas do módulo de
 * Biblioteca Agrícola.
 * Segue o padrão estabelecido nos módulos de Produtor, Fazenda, Talhão e
 * Operação.
 */
@Getter
public class AgriLibraryBusinessException extends BusinessException {

    private static final String METADATA_ITEM_ID = "agriLibraryItemId";
    private final AgriLibraryErrorCode agriLibraryErrorCode;
    private final Long agriLibraryItemId;

    private static HttpStatus resolveStatus(AgriLibraryErrorCode errorCode) {
        return switch (errorCode) {
            case AGRILIBRARY_CREATION_FAILED, AGRILIBRARY_UPDATE_FAILED, AGRILIBRARY_DEACTIVATION_FAILED,
                    AGRILIBRARY_READ_FAILED ->
                HttpStatus.INTERNAL_SERVER_ERROR;
            case AGRILIBRARY_NAME_ALREADY_EXISTS -> HttpStatus.CONFLICT;
            default -> HttpStatus.BAD_REQUEST;
        };
    }

    /**
     * Construtor para violações de regras de negócio (Camada de Aplicação).
     *
     * @param errorCode Código de erro específico do domínio
     * @param message   Mensagem detalhada para log e depuração
     * @param itemId    Identificador do recurso relacionado
     */
    public AgriLibraryBusinessException(AgriLibraryErrorCode errorCode, String message, Long itemId) {
        super(errorCode.getMessageKey(), message, resolveStatus(errorCode));
        this.agriLibraryErrorCode = errorCode;
        this.agriLibraryItemId = itemId;
        if (itemId != null) {
            addMetadata(METADATA_ITEM_ID, itemId);
        }
    }

    /**
     * Construtor para erros técnicos encapsulados (Camada de Infraestrutura).
     *
     * @param errorCode Código de erro específico do domínio
     * @param message   Mensagem descrevendo a falha técnica
     * @param itemId    Identificador do recurso relacionado
     * @param cause     A causa raiz da exceção
     */
    public AgriLibraryBusinessException(AgriLibraryErrorCode errorCode, String message, Long itemId, Throwable cause) {
        super(errorCode.getMessageKey(), message, cause, resolveStatus(errorCode));
        this.agriLibraryErrorCode = errorCode;
        this.agriLibraryItemId = itemId;
        if (itemId != null) {
            addMetadata(METADATA_ITEM_ID, itemId);
        }
    }
}
