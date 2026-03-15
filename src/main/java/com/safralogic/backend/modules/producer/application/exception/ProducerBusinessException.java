package com.safralogic.backend.modules.producer.application.exception;

import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.producer.domain.enums.ProducerErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;

import lombok.Getter;

/**
 * Exceção unificada para regras de negócio do módulo de Produtor.
 * Gerencia erros de validação (400), conflitos (409) e falhas técnicas (500).
 */
@Getter
public class ProducerBusinessException extends BusinessException {

    private static final String METADATA_IDENTIFIER = "identifier";
    private final ProducerErrorCode producerErrorCode;
    private final String identifier;

    /**
     * Resolve o status HTTP com base no código de erro do produtor.
     * Segue os padrões REST para mapear erros de domínio em respostas HTTP
     * apropriadas:
     * - 409 (Conflict) para violações de unicidade ou estado.
     * - 400 (Bad Request) para requisições inválidas ou dados inalterados.
     * - 500 (Internal Server Error) para falhas técnicas de escrita/persistência.
     *
     * Nota: Erros de recurso não encontrado (404) são gerenciados pela
     * ProducerNotFoundException.
     */
    private static HttpStatus resolveStatus(ProducerErrorCode errorCode) {
        return switch (errorCode) {
            case EMAIL_ALREADY_EXISTS, DOCUMENT_ALREADY_EXISTS -> HttpStatus.CONFLICT;

            case EMAIL_UNCHANGED -> HttpStatus.BAD_REQUEST;

            case PRODUCER_CREATION_FAILED, PRODUCER_UPDATE_FAILED, PRODUCER_DEACTIVATION_FAILED,
                    PRODUCER_READ_FAILED ->
                HttpStatus.INTERNAL_SERVER_ERROR;

            default -> HttpStatus.BAD_REQUEST;
        };
    }

    /**
     * Construtor para violações de regras de negócio (Validações).
     *
     * Uso ideal: Quando o fluxo de dados está correto tecnicamente, mas viola uma
     * regra de domínio. Ex: e-mail já existente ou e-mail inalterado.
     *
     * @param errorCode  Código mapeado para i18n em messages.properties
     * @param message    Mensagem detalhada para log interno
     * @param identifier Identificador do recurso relacionado (ex: email, cpf)
     */
    public ProducerBusinessException(ProducerErrorCode errorCode, String message, String identifier) {
        super(errorCode.getMessageKey(), message, resolveStatus(errorCode));
        this.producerErrorCode = errorCode;
        this.identifier = identifier;
        if (identifier != null)
            addMetadata(METADATA_IDENTIFIER, identifier);
    }

    /**
     * Construtor para falhas sistêmicas que interrompem uma operação de negócio
     * (Falhas Técnicas).
     *
     * Uso ideal: Dentro de blocos catch em adapters de infraestrutura para
     * preservar
     * a stack trace original enquanto reporta o contexto de negócio.
     * Ex: Erro de persistência no banco de dados.
     *
     * @param errorCode  Código mapeado para i18n
     * @param message    Mensagem detalhada para log
     * @param identifier Identificador do recurso para rastreabilidade
     * @param cause      A exceção original (Ex: DataAccessException) que causou a
     *                   falha
     */
    public ProducerBusinessException(ProducerErrorCode errorCode, String message, String identifier, Throwable cause) {
        super(errorCode.getMessageKey(), message, cause, resolveStatus(errorCode));
        this.producerErrorCode = errorCode;
        this.identifier = identifier;
        if (identifier != null)
            addMetadata(METADATA_IDENTIFIER, identifier);
    }
}
