package com.safralogic.backend.modules.cycle.api.dto.request;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.Set;
import java.util.stream.Collectors;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;

import org.junit.jupiter.api.Test;

/**
 * Colunas: harvested_bags numeric(12,2), harvested_area_hectares numeric(12,4) (a escala de fields.area) e
 * sale_price_per_bag numeric(10,2). Fora disso, 400 no pedido.
 */
class RecordHarvestRequestTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    private Set<String> messages(String bags, String area, String price) {
        RecordHarvestRequest request = new RecordHarvestRequest(bags == null ? null : new BigDecimal(bags),
                area == null ? null : new BigDecimal(area), price == null ? null : new BigDecimal(price));
        return validator.validate(request).stream().map(ConstraintViolation::getMessage)
                .collect(Collectors.toSet());
    }

    @Test
    void acceptsTheBagsAlone_orWithAreaAndPrice() {
        assertThat(messages("500", null, null)).isEmpty();
        assertThat(messages("0", "8.5", "70.00")).isEmpty();
        assertThat(messages("9999999999.99", "99999999.9999", "99999999.99")).isEmpty();
    }

    @Test
    void theBagsAreRequiredAndNotNegative() {
        assertThat(messages(null, null, null)).containsExactly("Informe as sacas colhidas (60 kg, do romaneio).");
        assertThat(messages("-1", null, null)).containsExactly("As sacas colhidas não podem ser negativas.");
    }

    @Test
    void areaAndPriceMustBePositiveWhenGiven() {
        assertThat(messages("500", "0", null)).containsExactly("A área colhida deve ser maior que zero.");
        assertThat(messages("500", null, "0")).containsExactly("O preço da saca deve ser maior que zero.");
    }

    @Test
    void refusesValuesBeyondTheColumns() {
        assertThat(messages("10000000000", null, null))
                .containsExactly("As sacas devem ter até 10 dígitos inteiros e 2 casas decimais.");
        assertThat(messages("500", "1.00001", null))
                .containsExactly("A área colhida deve ter até 8 dígitos inteiros e 4 casas decimais.");
        assertThat(messages("500", null, "70.001"))
                .containsExactly("O preço da saca deve ter até 8 dígitos inteiros e 2 casas decimais (centavos).");
    }
}
