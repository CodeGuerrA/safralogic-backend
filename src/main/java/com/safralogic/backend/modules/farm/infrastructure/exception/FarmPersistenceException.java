package com.safralogic.backend.modules.farm.infrastructure.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.farm.domain.enums.FarmErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;

import lombok.Getter;

/**
 * Exceção lançada para erros técnicos ou de persistência no módulo de Fazenda.
 * Segue o padrão de BusinessException com metadados para auditoria.
 */
@Getter
public class FarmPersistenceException extends BusinessException {

    private static final String METADATA_FARM_ID = "farmId";
    private final FarmErrorCode farmErrorCode;
    private final Long farmId;

    /**
     * Construtor completo com código de erro, mensagem, ID da fazenda e causa.
     */
    public FarmPersistenceException(FarmErrorCode errorCode, String message, Long farmId, Throwable cause) {
        super(errorCode.getMessageKey(), message, cause, HttpStatus.INTERNAL_SERVER_ERROR);
        this.farmErrorCode = errorCode;
        this.farmId = farmId;
        addMetadata(METADATA_FARM_ID, farmId);
    }

    /**
     * Construtor com código padrão de erro de atualização, mensagem, ID da fazenda
     * e causa.
     */
    public FarmPersistenceException(String message, Long farmId, Throwable cause) {
        super(FarmErrorCode.FARM_UPDATE_FAILED.getMessageKey(), message, cause, HttpStatus.INTERNAL_SERVER_ERROR);
        this.farmErrorCode = FarmErrorCode.FARM_UPDATE_FAILED;
        this.farmId = farmId;
        addMetadata(METADATA_FARM_ID, farmId);
    }

    /**
     * Construtor com código de erro, mensagem e ID da fazenda.
     */
    public FarmPersistenceException(FarmErrorCode errorCode, String message, Long farmId) {
        super(errorCode.getMessageKey(), message, HttpStatus.INTERNAL_SERVER_ERROR);
        this.farmErrorCode = errorCode;
        this.farmId = farmId;
        addMetadata(METADATA_FARM_ID, farmId);
    }

    /**
     * Construtor com código padrão de erro de atualização, mensagem e ID da
     * fazenda.
     */
    public FarmPersistenceException(String message, Long farmId) {
        super(FarmErrorCode.FARM_UPDATE_FAILED.getMessageKey(), message, HttpStatus.INTERNAL_SERVER_ERROR);
        this.farmErrorCode = FarmErrorCode.FARM_UPDATE_FAILED;
        this.farmId = farmId;
        addMetadata(METADATA_FARM_ID, farmId);
    }
}
