package com.safralogic.backend.modules.producer.api.dto.request;

import org.hibernate.validator.constraints.br.CNPJ;
import org.hibernate.validator.constraints.br.CPF;

import com.safralogic.backend.modules.producer.application.validator.DocumentUtils;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * DTO de requisição para criação de produtor.
 */
public record CreateProducerRequest(

                @Schema(description = "Nome do produtor", example = "João da Silva") @NotBlank(message = "O nome é obrigatório") @Size(min = 2, max = 100, message = "O nome deve ter entre 2 e 100 caracteres") String name,

                @Schema(description = "Email do produtor", example = "joao.silva@email.com") @NotBlank(message = "O email é obrigatório") @Email(message = "O email deve ser válido") String email,

                @Schema(description = "WhatsApp do produtor", example = "(34) 99999-8888") @Size(max = 255, message = "O WhatsApp deve ter no máximo 255 caracteres") String whatsapp,

                @Schema(description = "CPF do produtor (preencher se pessoa física)", example = "123.456.789-09") @CPF(message = "CPF inválido") String cpf,

                @Schema(description = "CNPJ do produtor (preencher se pessoa jurídica)", example = "11.222.333/0001-81") @CNPJ(message = "CNPJ inválido") String cnpj,

                @Schema(description = "Identificador de envio gerado pelo app (UUID), opcional. Reenviar o mesmo valor não cria outro produtor: devolve o já criado, com a mesma resposta da primeira vez. Vale por usuário.") UUID clientRequestId) {

        /** Forma anterior, sem identificador de envio (cliente web). */
        public CreateProducerRequest(String name, String email, String whatsapp, String cpf, String cnpj) {
                this(name, email, whatsapp, cpf, cnpj, null);
        }


        @AssertTrue(message = "Informe CPF ou CNPJ, não ambos")
        public boolean isDocumentValid() {
                return DocumentUtils.isValid(cpf, cnpj);
        }
}
