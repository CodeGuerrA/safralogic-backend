package com.safralogic.backend.modules.cycle.api.dto.request;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

import jakarta.validation.Validation;
import jakarta.validation.Validator;

import com.safralogic.backend.modules.cycle.domain.entity.Cycle;

/**
 * A regra dos números da colheita mora no domínio ({@link Cycle#isValidHarvest}); a API a repete em Bean Validation só
 * para a mensagem de cada campo. Este teste prende as duas às mesmas faixas (sinal e casas decimais).
 */
class RecordHarvestRequestMatchesDomainTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    private static final List<String> BAGS = Arrays.asList(null, "-0.01", "0", "500", "500.123", "99999999999", "9999999999.99");
    private static final List<String> AREAS = Arrays.asList(null, "-1", "0", "10", "10.12345", "123456789", "99999999.9999");
    private static final List<String> PRICES = Arrays.asList(null, "-1", "0", "70.00", "70.001", "123456789", "99999999.99");

    private static BigDecimal of(String value) {
        return value == null ? null : new BigDecimal(value);
    }

    @Test
    void harvestNumbers_areAcceptedByTheApiExactlyWhenTheDomainAccepts() {
        for (String bags : BAGS) {
            for (String area : AREAS) {
                for (String price : PRICES) {
                    var request = new RecordHarvestRequest(of(bags), of(area), of(price));

                    boolean apiAccepts = validator.validate(request).isEmpty();

                    assertThat(apiAccepts).as("sacas %s, área %s, preço %s", bags, area, price)
                            .isEqualTo(Cycle.isValidHarvest(of(bags), of(area), of(price)));
                }
            }
        }
    }
}
