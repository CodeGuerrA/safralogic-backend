package com.safralogic.backend.modules.producer.api.dto.request;

import org.hibernate.validator.constraints.br.CNPJ;
import org.hibernate.validator.constraints.br.CPF;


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

                @Schema(description = "WhatsApp do produtor", example = "(34) 99999-8888") @Size(max = 255, message = "O WhatsApp deve ter no máximo 255 caracteres") String whatsapp,

                @Schema(description = "CPF do produtor (preencher se pessoa física)", example = "123.456.789-09") @CPF(message = "CPF inválido") String cpf,

                @Schema(description = "CNPJ do produtor (preencher se pessoa jurídica)", example = "11.222.333/0001-81") @CNPJ(message = "CNPJ inválido") String cnpj) {

        /*
         * Na edição o documento é OPCIONAL: omitir os dois campos significa
         * "manter o que já está gravado". O valor é guardado como hash
         * irreversível (LGPD), então a tela não tem como exibi-lo para o
         * usuário conferir e reenviar — exigir o reenvio impediria corrigir
         * nome, e-mail ou WhatsApp de quem não soubesse o CPF de cor.
         *
         * O que continua proibido é mandar CPF E CNPJ juntos, que seria
         * ambíguo. Na CRIAÇÃO o documento segue obrigatório
         * (CreateProducerRequest), porque ali não há valor anterior a manter.
         */
        @AssertTrue(message = "Informe CPF ou CNPJ, não ambos")
        public boolean isDocumentValid() {
                boolean temCpf = cpf != null && !cpf.isBlank();
                boolean temCnpj = cnpj != null && !cnpj.isBlank();
                return !(temCpf && temCnpj);
        }
}
