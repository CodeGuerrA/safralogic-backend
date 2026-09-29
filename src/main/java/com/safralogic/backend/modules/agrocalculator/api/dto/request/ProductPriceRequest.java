package com.safralogic.backend.modules.agrocalculator.api.dto.request;

import java.math.BigDecimal;

import com.safralogic.backend.modules.agrocalculator.domain.model.ProductPrice;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;

@Schema(description = "Preço do corretivo para o custo da correção (opcional; nunca tem valor padrão)")
public record ProductPriceRequest(

        @Schema(description = "Preço do produto, em R$ por tonelada", example = "180.00") @DecimalMin(value = "0.0", inclusive = false, message = "O preço do produto deve ser maior que zero") BigDecimal pricePerTon,

        @Schema(description = "Frete até a propriedade, em R$ por tonelada (opcional)", example = "20.00", requiredMode = Schema.RequiredMode.NOT_REQUIRED) @DecimalMin(value = "0.0", message = "O frete não pode ser negativo") BigDecimal freightPerTon) {

    /** Sem preço, o cálculo segue sem custo; frete sem preço é recusado no domínio. */
    public static ProductPrice toDomain(ProductPriceRequest request) {
        return request == null ? null : ProductPrice.of(request.pricePerTon(), request.freightPerTon());
    }
}
