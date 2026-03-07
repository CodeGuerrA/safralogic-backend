package com.safralogic.backend.modules.producer.api.dto.request;

import org.hibernate.validator.constraints.br.CNPJ;
import org.hibernate.validator.constraints.br.CPF;

import com.safralogic.backend.modules.producer.application.validator.DocumentUtils;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * DTO de requisição para atualização de produtor.
 */
public record UpdateProducerRequest(

                @Schema(description = "Nome do produtor", example = "João da Silva Atualizado") @NotBlank(message = "O nome é obrigatório") @Size(min = 2, max = 100, message = "O nome deve ter entre 2 e 100 caracteres") String name,

                @Schema(description = "Email do produtor", example = "joao.novo@email.com") @NotBlank(message = "O email é obrigatório") @Email(message = "O email deve ser válido") String email,

                @Schema(description = "Telefone do produtor", example = "(34) 3333-4444") String phone,

                @Schema(description = "WhatsApp do produtor", example = "(34) 99999-8888") String whatsapp,

                @Schema(description = "CPF do produtor (preencher se pessoa física)", example = "123.456.789-09") @CPF(message = "CPF inválido") String cpf,

                @Schema(description = "CNPJ do produtor (preencher se pessoa jurídica)", example = "11.222.333/0001-81") @CNPJ(message = "CNPJ inválido") String cnpj) {

        @AssertTrue(message = "Informe CPF ou CNPJ, não ambos")
        public boolean isDocumentValid() {
                return DocumentUtils.isValid(cpf, cnpj);
        }
}
