package com.safralogic.backend.modules.cycle.api.dto.request;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.Set;
import java.util.stream.Collectors;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;

import org.junit.jupiter.api.Test;

/** Coluna expected_sale_price_per_bag numeric(10,2), como sale_price_per_bag: fora disso, 400 no pedido. */
class ExpectedPriceRequestTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    private Set<String> messages(String price) {
        return validator.validate(new ExpectedPriceRequest(price == null ? null : new BigDecimal(price))).stream()
                .map(ConstraintViolation::getMessage).collect(Collectors.toSet());
    }

    @Test
    void acceptsAPositivePrice_andNullToClear() {
        assertThat(messages("120.00")).isEmpty();
        assertThat(messages("99999999.99")).isEmpty();
        assertThat(messages(null)).isEmpty();
    }

    @Test
    void refusesZeroAndNegative() {
        assertThat(messages("0")).containsExactly("O preço esperado da saca deve ser maior que zero.");
        assertThat(messages("-1")).containsExactly("O preço esperado da saca deve ser maior que zero.");
    }

    @Test
    void refusesValuesBeyondTheColumn() {
        assertThat(messages("120.555")).hasSize(1);
        assertThat(messages("100000000.00")).hasSize(1);
    }
}
