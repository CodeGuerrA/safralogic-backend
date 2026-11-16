package com.safralogic.backend.modules.inventory.api.dto.request;

import java.math.BigDecimal;

import com.safralogic.backend.modules.inventory.domain.enums.InputCategory;
import com.safralogic.backend.modules.inventory.domain.enums.InventoryUnit;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record CreateInventoryItemRequest(
        @NotNull(message = "A fazenda é obrigatória") @Schema(description = "Fazenda dona do depósito", example = "1") Long farmId,

        @NotBlank(message = "O nome é obrigatório") @Size(max = 120, message = "O nome deve ter no máximo 120 caracteres") @Schema(example = "Ureia 45%") String name,

        @NotNull(message = "O grupo é obrigatório") InputCategory category,

        @NotNull(message = "A unidade é obrigatória") InventoryUnit unit,

        @DecimalMin(value = "0.000", message = "O estoque mínimo não pode ser negativo.") @Digits(integer = 11, fraction = 3, message = "O estoque mínimo aceita até 3 casas decimais.") @Schema(description = "Abaixo dele a tela avisa. Opcional.", nullable = true) BigDecimal minimumBalance,

        @Positive(message = "A quantidade inicial deve ser maior que zero.") @Digits(integer = 11, fraction = 3, message = "A quantidade aceita até 3 casas decimais.") @Schema(description = "Saldo inicial; entra no extrato como compra. Vem junto do preço unitário.", nullable = true) BigDecimal initialQuantity,

        @DecimalMin(value = "0.00", message = "O preço unitário não pode ser negativo.") @Digits(integer = 10, fraction = 4, message = "O preço aceita até 4 casas decimais.") @Schema(description = "Preço de cada unidade do saldo inicial, em R$.", nullable = true) BigDecimal initialUnitCost) {
}
