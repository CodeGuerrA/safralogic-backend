package com.safralogic.backend.modules.agrilibrary.infrastructure.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.agrilibrary.domain.enums.AgriLibraryErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;

import lombok.Getter;

/**
 * Exceção lançada para erros de persistência no módulo da biblioteca agrícola.
 * Segue o padrão de BusinessException com metadados para auditoria.
 */
@Getter
public class AgriLibraryPersistenceException extends BusinessException {

    private static final String METADATA_AGRI_LIBRARY_ID = "agriLibraryId";
    private final AgriLibraryErrorCode agriLibraryErrorCode;
    private final Long agriLibraryId;

    /**
     * Construtor completo com código de erro, mensagem, ID do item e causa.
     */
    public AgriLibraryPersistenceException(AgriLibraryErrorCode errorCode, String message, Long agriLibraryId,
            Throwable cause) {
        super(errorCode.getMessageKey(), message, cause, HttpStatus.INTERNAL_SERVER_ERROR);
        this.agriLibraryErrorCode = errorCode;
        this.agriLibraryId = agriLibraryId;
        addMetadata(METADATA_AGRI_LIBRARY_ID, agriLibraryId);
    }

    /**
     * Construtor com código padrão de erro de persistência, mensagem, ID do item e
     * causa.
     */
    public AgriLibraryPersistenceException(String message, Long agriLibraryId, Throwable cause) {
        super(AgriLibraryErrorCode.AGRI_LIBRARY_PERSISTENCE_ERROR.getMessageKey(), message, cause,
                HttpStatus.INTERNAL_SERVER_ERROR);
        this.agriLibraryErrorCode = AgriLibraryErrorCode.AGRI_LIBRARY_PERSISTENCE_ERROR;
        this.agriLibraryId = agriLibraryId;
        addMetadata(METADATA_AGRI_LIBRARY_ID, agriLibraryId);
    }

    /**
     * Construtor com código de erro, mensagem e ID do item.
     */
    public AgriLibraryPersistenceException(AgriLibraryErrorCode errorCode, String message, Long agriLibraryId) {
        super(errorCode.getMessageKey(), message, HttpStatus.INTERNAL_SERVER_ERROR);
        this.agriLibraryErrorCode = errorCode;
        this.agriLibraryId = agriLibraryId;
        addMetadata(METADATA_AGRI_LIBRARY_ID, agriLibraryId);
    }

    /**
     * Construtor com código padrão de erro de persistência, mensagem e ID do item.
     */
    public AgriLibraryPersistenceException(String message, Long agriLibraryId) {
        super(AgriLibraryErrorCode.AGRI_LIBRARY_PERSISTENCE_ERROR.getMessageKey(), message,
                HttpStatus.INTERNAL_SERVER_ERROR);
        this.agriLibraryErrorCode = AgriLibraryErrorCode.AGRI_LIBRARY_PERSISTENCE_ERROR;
        this.agriLibraryId = agriLibraryId;
        addMetadata(METADATA_AGRI_LIBRARY_ID, agriLibraryId);
    }
}
