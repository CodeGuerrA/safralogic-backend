package com.safralogic.backend.modules.farm.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.farm.domain.enums.FarmErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;

import lombok.Getter;

/**
 * Exceção lançada quando uma fazenda não é encontrada no sistema.
 * Segue o padrão de BusinessException com metadados para auditoria.
 */
@Getter
public class FarmNotFoundException extends BusinessException {

    private static final String METADATA_FARM_ID = "farmId";
    private final FarmErrorCode farmErrorCode;
    private final Long farmId;

    /**
     * Construtor completo com código de erro, mensagem, ID da fazenda e causa.
     */
    public FarmNotFoundException(FarmErrorCode errorCode, String message, Long farmId, Throwable cause) {
        super(errorCode.getMessageKey(), message, cause, HttpStatus.NOT_FOUND);
        this.farmErrorCode = errorCode;
        this.farmId = farmId;
        addMetadata(METADATA_FARM_ID, farmId);
    }

    /**
     * Construtor com mensagem padrão de fazenda não encontrada, ID da fazenda e
     * causa.
     */
    public FarmNotFoundException(String message, Long farmId, Throwable cause) {
        super(FarmErrorCode.FARM_NOT_FOUND.getMessageKey(), message, cause, HttpStatus.NOT_FOUND);
        this.farmErrorCode = FarmErrorCode.FARM_NOT_FOUND;
        this.farmId = farmId;
        addMetadata(METADATA_FARM_ID, farmId);
    }

    /**
     * Construtor com código de erro, mensagem e ID da fazenda.
     */
    public FarmNotFoundException(FarmErrorCode errorCode, String message, Long farmId) {
        super(errorCode.getMessageKey(), message, HttpStatus.NOT_FOUND);
        this.farmErrorCode = errorCode;
        this.farmId = farmId;
        addMetadata(METADATA_FARM_ID, farmId);
    }

    /**
     * Construtor com mensagem padrão de fazenda não encontrada e ID da fazenda.
     */
    public FarmNotFoundException(String message, Long farmId) {
        super(FarmErrorCode.FARM_NOT_FOUND.getMessageKey(), message, HttpStatus.NOT_FOUND);
        this.farmErrorCode = FarmErrorCode.FARM_NOT_FOUND;
        this.farmId = farmId;
        addMetadata(METADATA_FARM_ID, farmId);
    }

    /**
     * Construtor simplificado que recebe apenas o ID da fazenda.
     * Útil para chamadas breves em serviços de busca.
     */
    public FarmNotFoundException(Long farmId) {
        this("Fazenda nao encontrada", farmId);
    }
}
