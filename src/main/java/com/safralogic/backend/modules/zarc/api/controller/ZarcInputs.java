package com.safralogic.backend.modules.zarc.api.controller;

import com.safralogic.backend.modules.zarc.application.exception.ZarcBusinessException;
import com.safralogic.backend.modules.zarc.domain.enums.ZarcErrorCode;
import com.safralogic.backend.modules.zarc.domain.model.PlantingManagement;
import com.safralogic.backend.modules.zarc.domain.model.SoilGroup;
import com.safralogic.backend.modules.zarc.domain.model.ZarcFieldProfile;

/** A validação de borda do manejo e do NM, uma só para a consulta da janela e para o PUT do perfil (400 com os códigos do ZARC). */
final class ZarcInputs {

    private ZarcInputs() {
    }

    /** Nulo é "não pedido"; texto que não é um manejo conhecido é 400. */
    static PlantingManagement optionalManagement(String name) {
        return name == null ? null : requiredManagement(name);
    }

    /** O texto recebido fica fora da mensagem: ela vai para o log, e um valor com quebra de linha forjaria entradas. */
    static PlantingManagement requiredManagement(String name) {
        return PlantingManagement.fromName(name).orElseThrow(() -> new ZarcBusinessException(
                ZarcErrorCode.INVALID_MANAGEMENT, "Manejo desconhecido"));
    }

    /** Nulo é "sem solo"; código que não é de um grupo conhecido é 400. */
    static SoilGroup optionalSoilGroup(Integer soilCode) {
        return soilCode == null ? null : SoilGroup.fromCode(soilCode).orElseThrow(() -> new ZarcBusinessException(
                ZarcErrorCode.INVALID_SOIL_CODE, "Grupo de solo desconhecido: " + soilCode));
    }

    static Integer managementLevel(Integer level) {
        if (!ZarcFieldProfile.isValidLevel(level)) {
            throw new ZarcBusinessException(ZarcErrorCode.INVALID_MANAGEMENT_LEVEL,
                    "Nível de manejo fora de 1 a 4: " + level);
        }
        return level;
    }
}
