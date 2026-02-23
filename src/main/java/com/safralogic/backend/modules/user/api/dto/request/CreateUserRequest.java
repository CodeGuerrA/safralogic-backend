package com.safralogic.backend.modules.user.api.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

// DTO de requisição para criação de usuário
public record CreateUserRequest(
        // O Bean Validation (@NotNull, @Size, @Pattern, etc.) deve ficar concentrado
        // prioritariamente nos DTOs da camada de API.
        // Ele explica como um objeto, campo ou DTO deve aparecer na documentação da API
        // (Swagger UI / OpenAPI).
        // API DTOs (api/dto/) - contratos HTTP, com annotations de validação
        // (@NotBlank, @Email). Mudam quando a API muda.
        @Schema(description = "Primeiro nome do usuario", example = "João") @NotBlank(message = "O nome é obrigatório") @Size(min = 2, max = 50, message = "O nome deve ter entre 2 e 50 caracteres") String firstName,

        @Schema(description = "Sobrenome do usuario", example = "Silva") @NotBlank(message = "O sobrenome é obrigatório") @Size(min = 2, max = 50, message = "O sobrenome deve ter entre 2 e 50 caracteres") String lastName,

        @Schema(description = "Email do usuario", example = "joao.silva@email.com") @NotBlank(message = "O email é obrigatório") @Email(message = "O email deve ser válido") String email) {
}
