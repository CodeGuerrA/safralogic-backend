package com.safralogic.backend.modules.agrocalculator.api.dto.response;

import com.safralogic.backend.modules.agrocalculator.domain.model.CropDefaults;
import com.safralogic.backend.modules.agrocalculator.domain.model.CropDefaults.GypsumCrop;
import com.safralogic.backend.modules.agrocalculator.domain.model.CropDefaults.LimingTarget;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "O que a cultura do talhão preenche na calculadora, com a fonte de cada valor ou o motivo de não preencher. O PRNT nunca vem daqui.")
public record CropDefaultsResponse(
        @Schema(description = "Cultura reconhecida; ausente quando o texto do cadastro não é uma das culturas da tabela", example = "SOYBEAN") String crop,
        @Schema(description = "Nome da cultura reconhecida", example = "Soja") String cropLabel,
        @Schema(description = "Alvo da calagem pelo manual da região; ausente quando o manual não dá um valor para a cultura") LimingTargetResponse liming,
        @Schema(description = "Por que o alvo da calagem não foi preenchido", example = "A Circular Técnica 33 (Embrapa Cerrados) afirma V 50% só para a soja: escolha o V2 de Milho pelo manual.") String limingReason,
        @Schema(description = "Ciclo e cultura do gesso; ausente quando a cultura não é reconhecida") GypsumCropResponse gypsum) {

    @Schema(description = "Alvo da calagem; vem um só alvo conforme a região (pH no RS/SC; V% no Cerrado e em SP; V% e cultura do Quadro 8.1 em MG)")
    public record LimingTargetResponse(
            @Schema(description = "pH de referência do método SMP (RS/SC)", example = "PH_6_0") String targetPh,
            @Schema(description = "V2 do método da saturação por bases, em %", example = "60") Integer targetBaseSaturation,
            @Schema(description = "Linha do Quadro 8.1 (MG), com o mt e o X do método do Al e Ca+Mg") LimingCropResponse limingCrop,
            @Schema(description = "Manual e tabela de onde o valor saiu", example = "Manual RS/SC, 2016, Tabela 5.1") String source,
            @Schema(description = "Observação do manual que muda a escolha") String note) {

        static LimingTargetResponse from(LimingTarget target) {
            return new LimingTargetResponse(
                    target.targetPh() == null ? null : target.targetPh().name(),
                    target.targetBaseSaturation(),
                    target.limingCrop() == null ? null : LimingCropResponse.from(target.limingCrop()),
                    target.source(),
                    target.note());
        }
    }

    @Schema(description = "Ciclo da Circular Técnica 32 e cultura do Boletim 100 para o gesso")
    public record GypsumCropResponse(
            @Schema(description = "ANNUAL ou PERENNIAL; ausente nas culturas semiperenes", example = "ANNUAL") String cropCycleType,
            @Schema(description = "Fonte do ciclo", example = GypsumCrop.CYCLE_SOURCE) String cycleSource,
            @Schema(description = "Por que o ciclo não foi preenchido") String cycleReason,
            @Schema(description = "Cultura do Boletim 100 que dá o limite de m% do gesso", example = "GENERAL") String boletim100Crop,
            @Schema(description = "Fonte da cultura do Boletim 100", example = GypsumCrop.BOLETIM_100_SOURCE) String boletim100Source) {

        static GypsumCropResponse from(GypsumCrop gypsum) {
            return new GypsumCropResponse(
                    gypsum.cropCycleType() == null ? null : gypsum.cropCycleType().name(),
                    gypsum.cropCycleType() == null ? null : GypsumCrop.CYCLE_SOURCE,
                    gypsum.cycleReason(),
                    gypsum.boletim100Crop().name(),
                    GypsumCrop.BOLETIM_100_SOURCE);
        }
    }

    public static CropDefaultsResponse from(CropDefaults defaults) {
        return new CropDefaultsResponse(
                defaults.crop() == null ? null : defaults.crop().name(),
                defaults.crop() == null ? null : defaults.crop().getLabel(),
                defaults.liming() == null ? null : LimingTargetResponse.from(defaults.liming()),
                defaults.limingReason(),
                defaults.gypsum() == null ? null : GypsumCropResponse.from(defaults.gypsum()));
    }
}
