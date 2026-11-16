package com.safralogic.backend.modules.reports.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Assunto e mensagem do e-mail do relatório. Não há campo de destinatário de propósito: o endereço é o do
 * produtor dono do relatório, resolvido no servidor. O assunto não aceita quebra de linha (injeção de
 * cabeçalho); a mensagem é texto puro e vai escapada para o HTML.
 */
public record ReportEmailRequest(
        @NotBlank(message = "Informe o assunto.")
        @Size(max = 150, message = "O assunto aceita até 150 caracteres.")
        @Pattern(regexp = "[^\\r\\n]*", message = "O assunto não pode ter quebra de linha.")
        String subject,

        @NotBlank(message = "Escreva a mensagem.")
        @Size(max = 5000, message = "A mensagem aceita até 5.000 caracteres.")
        String message) {
}
