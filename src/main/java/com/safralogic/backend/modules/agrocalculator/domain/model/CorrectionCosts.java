package com.safralogic.backend.modules.agrocalculator.domain.model;

import static com.safralogic.backend.modules.agrocalculator.domain.model.AgronomicFormat.operand;
import static com.safralogic.backend.modules.agrocalculator.domain.model.AgronomicFormat.result;
import static com.safralogic.backend.modules.agrocalculator.domain.model.AgronomicFormat.rounded;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.ArrayList;
import java.util.List;

/**
 * Custo da correção e os passos dele na fita, iguais para todos os métodos: sempre sobre
 * a dose aplicada já arredondada, que é a que se compra, e o preço posto na propriedade.
 * Dinheiro arredondado só no fim, com 2 casas, pela NBR 5891 (a regra das doses).
 */
public final class CorrectionCosts {

    private static final int MONEY_SCALE = 2;
    /** A dose e o total de calcário aparecem como no visor e no passo do total: 4,60, não 4,6. */
    private static final int LIME_SCALE = 2;
    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");
    private static final BigDecimal KG_PER_TON = new BigDecimal("1000");
    private static final Priced NONE = new Priced(null, List.of());

    /** O custo e os passos que o explicam; sem preço, custo nulo e nenhum passo. */
    public record Priced(CorrectionCost cost, List<CalculationStep> steps) {
    }

    private CorrectionCosts() {
    }

    /**
     * Calcário: dose em t/ha. Traz também a tonelada efetiva, (preço posto) × 100 / PRNT,
     * que é como se compara no Brasil o custo de calcários de PRNT diferentes.
     */
    public static Priced lime(ProductPrice price, BigDecimal prnt, BigDecimal dosePerHectareTons,
            BigDecimal totalTons) {
        if (price == null) {
            return NONE;
        }
        BigDecimal delivered = price.deliveredPerTon();
        List<CalculationStep> steps = new ArrayList<>(deliveredStep(price));

        BigDecimal exactEffective = delivered.multiply(ONE_HUNDRED).divide(prnt, MathContext.DECIMAL64);
        steps.add(new CalculationStep("Custo da tonelada efetiva", "preço posto × 100 / PRNT",
                operand(delivered) + " × 100 / " + operand(prnt) + " = " + rounded(exactEffective, MONEY_SCALE),
                money(exactEffective), "R$/t", null));

        BigDecimal exactPerHectare = dosePerHectareTons.multiply(delivered);
        steps.add(new CalculationStep("Custo por hectare", "dose aplicada × preço posto",
                result(dosePerHectareTons, LIME_SCALE) + " × " + operand(delivered) + " = "
                        + rounded(exactPerHectare, MONEY_SCALE),
                money(exactPerHectare), "R$/ha", null));

        BigDecimal totalCost = null;
        if (totalTons != null) {
            BigDecimal exactTotal = totalTons.multiply(delivered);
            totalCost = money(exactTotal);
            steps.add(new CalculationStep("Custo do talhão", "total × preço posto",
                    result(totalTons, LIME_SCALE) + " × " + operand(delivered) + " = "
                            + rounded(exactTotal, MONEY_SCALE),
                    totalCost, "R$", null));
        }
        return new Priced(new CorrectionCost(price.pricePerTon(), price.freightPerTon(), money(delivered),
                money(exactEffective), money(exactPerHectare), totalCost), List.copyOf(steps));
    }

    /** Gesso: dose em kg/ha e total em kg; o preço é por tonelada. */
    public static Priced gypsum(ProductPrice price, BigDecimal dosePerHectareKg, BigDecimal totalKg) {
        if (price == null) {
            return NONE;
        }
        BigDecimal delivered = price.deliveredPerTon();
        List<CalculationStep> steps = new ArrayList<>(deliveredStep(price));

        BigDecimal exactPerHectare = dosePerHectareKg.multiply(delivered).divide(KG_PER_TON);
        steps.add(new CalculationStep("Custo por hectare", "dose aplicada (kg/ha) ÷ 1.000 × preço posto",
                operand(dosePerHectareKg) + " ÷ 1.000 × " + operand(delivered) + " = "
                        + rounded(exactPerHectare, MONEY_SCALE),
                money(exactPerHectare), "R$/ha", null));

        BigDecimal totalCost = null;
        if (totalKg != null) {
            BigDecimal exactTotal = totalKg.multiply(delivered).divide(KG_PER_TON);
            totalCost = money(exactTotal);
            steps.add(new CalculationStep("Custo do talhão", "total (kg) ÷ 1.000 × preço posto",
                    operand(totalKg) + " ÷ 1.000 × " + operand(delivered) + " = "
                            + rounded(exactTotal, MONEY_SCALE),
                    totalCost, "R$", null));
        }
        return new Priced(new CorrectionCost(price.pricePerTon(), price.freightPerTon(), money(delivered), null,
                money(exactPerHectare), totalCost), List.copyOf(steps));
    }

    /** Só aparece com frete: sem ele, o preço posto é o próprio preço. */
    private static List<CalculationStep> deliveredStep(ProductPrice price) {
        if (price.freightPerTon() == null) {
            return List.of();
        }
        BigDecimal delivered = price.deliveredPerTon();
        return List.of(new CalculationStep("Preço posto na propriedade", "preço + frete",
                operand(price.pricePerTon()) + " + " + operand(price.freightPerTon()) + " = "
                        + rounded(delivered, MONEY_SCALE),
                money(delivered), "R$/t", null));
    }

    private static BigDecimal money(BigDecimal value) {
        return AgronomicRounding.round(value, MONEY_SCALE);
    }
}
