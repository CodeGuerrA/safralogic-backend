package com.safralogic.backend.modules.inventory.api.dto.request;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import jakarta.validation.Validation;
import jakarta.validation.Validator;

import com.safralogic.backend.modules.inventory.domain.entity.InventoryItem;

/**
 * A regra de uma compra e de uma contagem mora no domínio ({@link InventoryItem}); a API a repete em Bean Validation só
 * para devolver a mensagem de cada campo. Este teste prende as duas às mesmas faixas: se uma mudar sozinha, ele quebra.
 */
class StockRequestsMatchDomainTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    private static final List<String> QUANTITIES = List.of("-1", "-0.001", "0", "0.001", "1", "250.5");
    private static final List<String> COSTS = List.of("-1", "-0.01", "0", "0.0001", "38.5");

    @Test
    void purchaseQuantityAndCost_acceptExactlyWhatTheDomainAccepts() {
        for (String quantity : QUANTITIES) {
            for (String cost : COSTS) {
                var request = new RegisterEntryRequest(new BigDecimal(quantity), new BigDecimal(cost),
                        LocalDate.now().minusDays(1), null);

                boolean apiAccepts = validator.validate(request).isEmpty();

                assertThat(apiAccepts).as("quantidade %s, preço %s", quantity, cost)
                        .isEqualTo(InventoryItem.isValidEntry(new BigDecimal(quantity), new BigDecimal(cost)));
            }
        }
    }

    @Test
    void purchaseDate_isRefusedByTheApiExactlyWhenTheDomainRefusesIt() {
        LocalDate today = LocalDate.now();
        for (LocalDate day : List.of(today.minusDays(30), today.minusDays(1), today.plusDays(2), today.plusYears(1))) {
            var request = new RegisterEntryRequest(BigDecimal.ONE, BigDecimal.ONE, day, null);

            boolean apiAccepts = validator.validate(request).isEmpty();

            assertThat(apiAccepts).as("data %s", day).isEqualTo(InventoryItem.isValidEntryDate(day, today));
        }
    }

    @Test
    void countedBalance_isAcceptedByTheApiExactlyWhenTheDomainAccepts() {
        for (String counted : List.of("-1", "-0.001", "0", "0.001", "120")) {
            var request = new AdjustStockRequest(new BigDecimal(counted), "contagem");

            assertThat(validator.validate(request).isEmpty()).as("saldo contado %s", counted)
                    .isEqualTo(InventoryItem.isValidCount(new BigDecimal(counted)));
        }
    }
}
