package com.safralogic.backend.modules.agrilibrary.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.agrilibrary.domain.enums.AgriLibraryErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;

import lombok.Getter;

/**
 * Exceção lançada quando um item da biblioteca agrícola não é encontrado.
 * Segue o padrão de BusinessException com metadados para auditoria.
 */
@Getter
public class AgriLibraryNotFoundException extends BusinessException {

    private static final String METADATA_AGRI_LIBRARY_ID = "agriLibraryId";
    private final AgriLibraryErrorCode agriLibraryErrorCode;
    private final Long agriLibraryId;

    /**
     * Construtor completo com código de erro, mensagem, ID do item e causa.
     */
    public AgriLibraryNotFoundException(AgriLibraryErrorCode errorCode, String message, Long agriLibraryId,
            Throwable cause) {
        super(errorCode.getMessageKey(), message, cause, HttpStatus.NOT_FOUND);
        this.agriLibraryErrorCode = errorCode;
        this.agriLibraryId = agriLibraryId;
        addMetadata(METADATA_AGRI_LIBRARY_ID, agriLibraryId);
    }

    /**
     * Construtor com mensagem padrão, ID do item e causa.
     */
    public AgriLibraryNotFoundException(String message, Long agriLibraryId, Throwable cause) {
        super(AgriLibraryErrorCode.AGRI_LIBRARY_NOT_FOUND.getMessageKey(), message, cause, HttpStatus.NOT_FOUND);
        this.agriLibraryErrorCode = AgriLibraryErrorCode.AGRI_LIBRARY_NOT_FOUND;
        this.agriLibraryId = agriLibraryId;
        addMetadata(METADATA_AGRI_LIBRARY_ID, agriLibraryId);
    }

    /**
     * Construtor com código de erro, mensagem e ID do item.
     */
    public AgriLibraryNotFoundException(AgriLibraryErrorCode errorCode, String message, Long agriLibraryId) {
        super(errorCode.getMessageKey(), message, HttpStatus.NOT_FOUND);
        this.agriLibraryErrorCode = errorCode;
        this.agriLibraryId = agriLibraryId;
        addMetadata(METADATA_AGRI_LIBRARY_ID, agriLibraryId);
    }

    /**
     * Construtor com mensagem padrão e ID do item.
     */
    public AgriLibraryNotFoundException(String message, Long agriLibraryId) {
        super(AgriLibraryErrorCode.AGRI_LIBRARY_NOT_FOUND.getMessageKey(), message, HttpStatus.NOT_FOUND);
        this.agriLibraryErrorCode = AgriLibraryErrorCode.AGRI_LIBRARY_NOT_FOUND;
        this.agriLibraryId = agriLibraryId;
        addMetadata(METADATA_AGRI_LIBRARY_ID, agriLibraryId);
    }

    /**
     * Construtor simplificado que recebe apenas o ID do item.
     */
    public AgriLibraryNotFoundException(Long agriLibraryId) {
        this("Item da biblioteca agricola nao encontrado", agriLibraryId);
    }
}
