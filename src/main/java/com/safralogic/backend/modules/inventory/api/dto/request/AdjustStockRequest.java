package com.safralogic.backend.modules.inventory.api.dto.request;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AdjustStockRequest(
        @NotNull(message = "O saldo contado é obrigatório") @DecimalMin(value = "0.000", message = "O saldo contado não pode ser negativo.") @Digits(integer = 11, fraction = 3, message = "O saldo aceita até 3 casas decimais.") BigDecimal countedBalance,

        @NotBlank(message = "O motivo do ajuste é obrigatório") @Size(max = 255, message = "O motivo deve ter no máximo 255 caracteres") String reason) {
}
