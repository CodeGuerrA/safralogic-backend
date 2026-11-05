package com.safralogic.backend.shared.exception.dto;

import java.time.LocalDateTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

/**
 * DTO padronizado para respostas de erro da API.
 * Segue o padrão RFC 7807 (Problem Details) adaptado.
 */
@Getter
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AdvancedErrorResponse {

    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private final LocalDateTime timestamp;

    private final int status;

    private final String error;

    private final List<String> messages;

    private final String path;

    /** Código estável de máquina (ex.: REMOTE_WIPE_REQUESTED); ausente quando o erro não define um. */
    private final String code;
}
