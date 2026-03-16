package com.safralogic.backend.modules.agrilibrary.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.agrilibrary.domain.enums.AgriLibraryErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;

import lombok.Getter;

/**
 * Exceção de "Recurso não encontrado" para a Biblioteca Agrícola.
 * Segue o padrão de BusinessException com resolveStatus para consistência.
 */
@Getter
public class AgriLibraryNotFoundException extends BusinessException {

    private static final String METADATA_ITEM_ID = "agriLibraryItemId";
    private final AgriLibraryErrorCode operationErrorCode;
    private final Long agriLibraryItemId;

    private static HttpStatus resolveStatus(AgriLibraryErrorCode errorCode) {
        return switch (errorCode) {
            case AGRILIBRARY_NOT_FOUND -> HttpStatus.NOT_FOUND;
            default -> HttpStatus.INTERNAL_SERVER_ERROR;
        };
    }

    /**
     * Construtor para recurso não encontrado.
     *
     * @param errorCode Código de erro específico do domínio
     * @param message   Mensagem detalhada para log e depuração
     * @param itemId    Identificador do recurso relacionado
     */
    public AgriLibraryNotFoundException(AgriLibraryErrorCode errorCode, String message, Long itemId) {
        super(errorCode.getMessageKey(), message, resolveStatus(errorCode));
        this.operationErrorCode = errorCode;
        this.agriLibraryItemId = itemId;
        if (itemId != null) {
            addMetadata(METADATA_ITEM_ID, itemId);
        }
    }
}
