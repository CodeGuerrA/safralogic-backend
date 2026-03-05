package com.safralogic.backend.modules.agrilibrary.infrastructure.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.agrilibrary.domain.enums.AgriLibraryErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;

import lombok.Getter;

@Getter
/**
 * Exceção padronizada para o módulo.
 * Implementa a regra de 2 construtores para separação de responsabilidades entre camadas.
 */
public class AgriLibraryPersistenceException extends BusinessException {

    private static final String METADATA_LIBRARY_ID = "libraryId";
    private final AgriLibraryErrorCode libraryErrorCode;
    private final Long libraryId;

    /**
     * Construtor para violações de regras de negócio (Camada de Aplicação).
     * Utilizado quando uma validação falha sem disparar uma exceção de sistema.
     *
     * @param errorCode Código de erro específico do domínio
     * @param message Mensagem detalhada para log e depuração
     * @param identifier Identificador do recurso relacionado (ID, Email, etc.)
     */
    public AgriLibraryPersistenceException(AgriLibraryErrorCode errorCode, String message, Long libraryId) {
        super(errorCode.getMessageKey(), message, HttpStatus.INTERNAL_SERVER_ERROR);
        this.libraryErrorCode = errorCode;
        this.libraryId = libraryId;
        addMetadata(METADATA_LIBRARY_ID, libraryId);
    }

    /**
     * Construtor para erros técnicos encapsulados (Camada de Infraestrutura).
     * Utilizado para envolver exceções de frameworks (Spring, Keycloak, etc.) mantendo o contexto.
     *
     * @param message Mensagem descrevendo a falha técnica
     * @param identifier Identificador do recurso relacionado
     * @param cause A causa raiz da exceção
     */
    public AgriLibraryPersistenceException(String message, Long libraryId, Throwable cause) {
        super(AgriLibraryErrorCode.AGRI_LIBRARY_PERSISTENCE_ERROR.getMessageKey(), message, cause, HttpStatus.INTERNAL_SERVER_ERROR);
        this.libraryErrorCode = AgriLibraryErrorCode.AGRI_LIBRARY_PERSISTENCE_ERROR;
        this.libraryId = libraryId;
        addMetadata(METADATA_LIBRARY_ID, libraryId);
    }
}
