package com.safralogic.backend.modules.inventory.api.dto.request;

import java.math.BigDecimal;

import com.safralogic.backend.modules.inventory.domain.enums.InputCategory;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** A unidade e o saldo não mudam por aqui: a unidade fica fixa e o saldo muda só por lançamento. */
public record UpdateInventoryItemRequest(
        @NotBlank(message = "O nome é obrigatório") @Size(max = 120, message = "O nome deve ter no máximo 120 caracteres") String name,

        @NotNull(message = "O grupo é obrigatório") InputCategory category,

        @DecimalMin(value = "0.000", message = "O estoque mínimo não pode ser negativo.") @Digits(integer = 11, fraction = 3, message = "O estoque mínimo aceita até 3 casas decimais.") BigDecimal minimumBalance) {
}
