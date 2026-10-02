package com.safralogic.backend.modules.agrocalculator.domain.model;

import java.math.BigDecimal;

import com.safralogic.backend.modules.agrocalculator.application.exception.AgroCalculationBusinessException;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgroCalculationErrorCode;

/**
 * Preço do corretivo informado pelo agrônomo, em R$ por tonelada do produto, e o frete
 * até a propriedade (opcional). Nunca tem valor padrão: preço é do fornecedor, como o
 * PRNT é do calcário. Moeda única (real): o valor não sai do cálculo nem é somado a
 * outro dinheiro, então um Money com moeda seria abstração sem problema a resolver.
 */
public record ProductPrice(BigDecimal pricePerTon, BigDecimal freightPerTon) {

    public ProductPrice {
        if (pricePerTon == null || pricePerTon.signum() <= 0) {
            throw new AgroCalculationBusinessException(AgroCalculationErrorCode.AGRO_CALCULATION_OUT_OF_RANGE,
                    "O preço do produto deve ser maior que zero");
        }
        if (freightPerTon != null && freightPerTon.signum() < 0) {
            throw new AgroCalculationBusinessException(AgroCalculationErrorCode.AGRO_CALCULATION_NEGATIVE_VALUE,
                    "O frete não pode ser negativo: " + freightPerTon);
        }
    }

    /** Nulo sem preço nem frete (o cálculo segue sem custo); frete sem preço é recusado. */
    public static ProductPrice of(BigDecimal pricePerTon, BigDecimal freightPerTon) {
        if (pricePerTon == null && freightPerTon == null) {
            return null;
        }
        if (pricePerTon == null) {
            throw new AgroCalculationBusinessException(AgroCalculationErrorCode.AGRO_CALCULATION_MISSING_VALUE,
                    "Informe o preço do produto junto com o frete");
        }
        return new ProductPrice(pricePerTon, freightPerTon);
    }

    /** Preço posto na propriedade: produto + frete. */
    public BigDecimal deliveredPerTon() {
        return freightPerTon == null ? pricePerTon : pricePerTon.add(freightPerTon);
    }
}
