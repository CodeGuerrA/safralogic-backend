package com.safralogic.backend.modules.agrocalculator.application.service;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.agrocalculator.application.exception.SoilCalculationUnavailableException;
import com.safralogic.backend.modules.agrocalculator.application.facade.CropDefaultsReader;
import com.safralogic.backend.modules.agrocalculator.domain.enums.SoilRegion;
import com.safralogic.backend.modules.agrocalculator.domain.model.CropDefaults;
import com.safralogic.backend.modules.farm.application.facade.FarmReader;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.field.application.facade.OwnedFieldFinder;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.shared.util.NamedPhrase;

import lombok.RequiredArgsConstructor;

/**
 * De onde a conta de um talhão parte: o talhão do dono, a região da fazenda e o que a cultura dá de alvo. O que
 * falta (cultura, estado da fazenda) vira {@link SoilCalculationUnavailableException} com o que fazer na tela.
 */
@Component
@RequiredArgsConstructor
class FieldSoilContextResolver {

    private final OwnedFieldFinder fieldFinder;
    private final FarmReader farmReader;
    private final CropDefaultsReader cropDefaults;

    record Context(Field field, SoilRegion region, CropDefaults defaults) {

        SoilCalculationUnavailableException noTarget() {
            String reason = defaults.limingReason();
            return new SoilCalculationUnavailableException("Para " + NamedPhrase.of("o talhão", field.getIdentification())
                    + ": "
                    + (reason != null ? reason : "a cultura do talhão não dá alvo para esta região.")
                    + " Confira a cultura na ficha do talhão.");
        }
    }

    /** O talhão do dono; a conferência é da facade do módulo do talhão. */
    Field ownedField(Long fieldId, String userId) {
        return fieldFinder.findFieldById(fieldId, userId);
    }

    /** O talhão do dono com a região da fazenda e o que a cultura dá de alvo; exige cultura e UF. */
    Context context(Long fieldId, String userId) {
        Field field = ownedField(fieldId, userId);
        requireCrop(field);
        Farm farm = farmReader.findFarmById(field.getFarmId(), userId);
        SoilRegion region = SoilRegion.ofUf(farm.getState());
        if (region == SoilRegion.UNDEFINED) {
            throw new SoilCalculationUnavailableException("A fazenda " + NamedPhrase.of("do talhão", field.getIdentification())
                    + " não tem o estado (UF) informado, e o método de cálculo depende da região. "
                    + "Informe o estado na ficha da fazenda.");
        }
        return new Context(field, region, cropDefaults.resolveCropDefaults(region, field.getCurrentCrop()));
    }

    static void requireCrop(Field field) {
        if (field.getCurrentCrop() == null || field.getCurrentCrop().isBlank()) {
            throw new SoilCalculationUnavailableException(NamedPhrase.of("O talhão", field.getIdentification())
                    + " não tem cultura informada. Informe a cultura na ficha do talhão.");
        }
    }
}
