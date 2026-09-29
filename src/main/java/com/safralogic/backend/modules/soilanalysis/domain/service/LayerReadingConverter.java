package com.safralogic.backend.modules.soilanalysis.domain.service;

import java.math.BigDecimal;
import java.util.List;

import com.safralogic.backend.modules.soilanalysis.domain.enums.ClayReportedUnit;
import com.safralogic.backend.modules.soilanalysis.domain.enums.EditableLayerField;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ExchangeableCation;
import com.safralogic.backend.modules.soilanalysis.domain.enums.LayerReadingUnit;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ReportedUnit;
import com.safralogic.backend.modules.soilanalysis.domain.model.LayerReading;

/**
 * Leva um teor da unidade do laudo para a canônica da camada, na revisão
 * (EXT-08). Não tem fator próprio: delega ao CationConcentrationConverter, o
 * mesmo da extração, para a conta ter uma fonte só.
 */
public class LayerReadingConverter {

    private static final List<LayerReadingUnit> CHARGE_OR_MASS =
            List.of(LayerReadingUnit.CMOLC_DM3, LayerReadingUnit.MMOLC_DM3, LayerReadingUnit.MG_DM3);
    // H+Al é titulação: não há peso equivalente para mg/dm³.
    private static final List<LayerReadingUnit> CHARGE_ONLY =
            List.of(LayerReadingUnit.CMOLC_DM3, LayerReadingUnit.MMOLC_DM3);
    private static final List<LayerReadingUnit> CLAY = List.of(LayerReadingUnit.PERCENT, LayerReadingUnit.G_KG);

    private final CationConcentrationConverter converter;

    public LayerReadingConverter(CationConcentrationConverter converter) {
        this.converter = converter;
    }

    /** Unidades em que o campo pode vir do laudo; vazia para pH, SMP, MO e P (sem conversão). */
    public List<LayerReadingUnit> acceptedUnits(EditableLayerField field) {
        return switch (field) {
            case CALCIUM, MAGNESIUM, POTASSIUM, SODIUM, ALUMINUM -> CHARGE_OR_MASS;
            case POTENTIAL_ACIDITY -> CHARGE_ONLY;
            case CLAY_PERCENT -> CLAY;
            default -> List.of();
        };
    }

    public BigDecimal toCanonical(EditableLayerField field, LayerReading reading) {
        if (!acceptedUnits(field).contains(reading.unit())) {
            throw new IllegalArgumentException(
                    "A unidade " + reading.unit() + " não vale para " + field.label() + ".");
        }
        if (reading.value().signum() < 0) {
            throw new IllegalArgumentException("O valor de " + field.label() + " não pode ser negativo.");
        }
        return switch (field) {
            case CALCIUM -> cation(reading, ExchangeableCation.CALCIUM);
            case MAGNESIUM -> cation(reading, ExchangeableCation.MAGNESIUM);
            case POTASSIUM -> cation(reading, ExchangeableCation.POTASSIUM);
            case SODIUM -> cation(reading, ExchangeableCation.SODIUM);
            case ALUMINUM -> cation(reading, ExchangeableCation.ALUMINUM);
            case POTENTIAL_ACIDITY -> converter.potentialAcidityToCmolcPerDm3(reading.value(), charge(reading.unit()));
            case CLAY_PERCENT -> converter.clayToPercent(reading.value(),
                    reading.unit() == LayerReadingUnit.G_KG ? ClayReportedUnit.G_KG : ClayReportedUnit.PERCENT);
            default -> throw new IllegalStateException("Campo sem conversão: " + field);
        };
    }

    /** A unidade da leitura da extração no vocabulário da revisão. */
    public static LayerReadingUnit of(ReportedUnit unit) {
        return switch (unit) {
            case CMOLC_DM3 -> LayerReadingUnit.CMOLC_DM3;
            case MMOLC_DM3 -> LayerReadingUnit.MMOLC_DM3;
            case MG_DM3 -> LayerReadingUnit.MG_DM3;
        };
    }

    public static LayerReadingUnit of(ClayReportedUnit unit) {
        return unit == ClayReportedUnit.G_KG ? LayerReadingUnit.G_KG : LayerReadingUnit.PERCENT;
    }

    private BigDecimal cation(LayerReading reading, ExchangeableCation cation) {
        return converter.toCmolcPerDm3(reading.value(), cation, charge(reading.unit()));
    }

    private static ReportedUnit charge(LayerReadingUnit unit) {
        return switch (unit) {
            case CMOLC_DM3 -> ReportedUnit.CMOLC_DM3;
            case MMOLC_DM3 -> ReportedUnit.MMOLC_DM3;
            case MG_DM3 -> ReportedUnit.MG_DM3;
            default -> throw new IllegalStateException("Unidade de argila em teor de carga: " + unit);
        };
    }
}
