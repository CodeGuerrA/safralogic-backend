package com.safralogic.backend.modules.agrocalculator.domain.model;

import com.safralogic.backend.modules.agrocalculator.domain.enums.Boletim100GypsumCrop;
import com.safralogic.backend.modules.agrocalculator.domain.enums.CropCycleType;
import com.safralogic.backend.modules.agrocalculator.domain.enums.FieldCrop;
import com.safralogic.backend.modules.agrocalculator.domain.enums.LimingCrop;
import com.safralogic.backend.modules.agrocalculator.domain.enums.TargetPh;

/**
 * O que a cultura do talhão preenche na calculadora (CALC-09). Cada valor traz a fonte;
 * quando não há valor, o motivo diz por quê. O PRNT nunca entra aqui: é do calcário, não
 * da cultura.
 *
 * @param crop          cultura reconhecida; nula quando o texto do cadastro não é uma delas
 * @param liming        alvo da calagem pelo manual da região; nulo quando não há
 * @param limingReason  por que o alvo não foi preenchido; nulo quando foi
 * @param gypsum        ciclo e linha do Boletim 100 do gesso; nulo quando a cultura é desconhecida
 */
public record CropDefaults(FieldCrop crop, LimingTarget liming, String limingReason, GypsumCrop gypsum) {

    public static CropDefaults unknown(String reason) {
        return new CropDefaults(null, null, reason, null);
    }

    /**
     * Um só dos alvos vem preenchido conforme a região: pH no RS/SC (SMP), V% no Cerrado e em
     * SP, V% e cultura do Quadro 8.1 em MG (os dois métodos do manual).
     *
     * @param note observação do manual que muda a escolha; nula quando não há
     */
    public record LimingTarget(TargetPh targetPh, Integer targetBaseSaturation, LimingCrop limingCrop,
            String source, String note) {
    }

    /**
     * @param cropCycleType  ciclo da Circular Técnica 32; nulo nas semiperenes
     * @param cycleReason    por que o ciclo não foi preenchido; nulo quando foi
     * @param boletim100Crop linha do Boletim 100 que dá o limite de m% do gesso
     */
    public record GypsumCrop(CropCycleType cropCycleType, String cycleReason, Boletim100GypsumCrop boletim100Crop) {

        public static final String CYCLE_SOURCE = "Circular Técnica 32, Embrapa Cerrados, 2005";
        public static final String BOLETIM_100_SOURCE = "Boletim 100, IAC, 2. ed., 1996, item 6.4";
    }
}
