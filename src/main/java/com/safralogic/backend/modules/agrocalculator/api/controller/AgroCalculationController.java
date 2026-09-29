package com.safralogic.backend.modules.agrocalculator.api.controller;

import java.util.Arrays;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

import com.safralogic.backend.modules.agrocalculator.api.dto.request.AluminumCalciumMagnesiumLimingRequest;
import com.safralogic.backend.modules.agrocalculator.api.dto.request.Boletim100GypsumRequest;
import com.safralogic.backend.modules.agrocalculator.api.dto.request.GypsumRequirementRequest;
import com.safralogic.backend.modules.agrocalculator.api.dto.request.LimingRequirementRequest;
import com.safralogic.backend.modules.agrocalculator.api.dto.request.SoilSampleRequest;
import com.safralogic.backend.modules.agrocalculator.api.dto.response.AluminumCalciumMagnesiumLimingResponse;
import com.safralogic.backend.modules.agrocalculator.api.dto.response.Boletim100GypsumCropResponse;
import com.safralogic.backend.modules.agrocalculator.api.dto.response.CationBalanceResponse;
import com.safralogic.backend.modules.agrocalculator.api.dto.response.CropDefaultsResponse;
import com.safralogic.backend.modules.agrocalculator.api.dto.response.GypsumRequirementResponse;
import com.safralogic.backend.modules.agrocalculator.api.dto.response.LimingCropResponse;
import com.safralogic.backend.modules.agrocalculator.api.dto.response.LimingRequirementResponse;
import com.safralogic.backend.modules.agrocalculator.api.dto.response.MethodReferenceResponse;
import com.safralogic.backend.modules.agrocalculator.api.dto.response.SoilFertilityIndicesResponse;
import com.safralogic.backend.modules.agrocalculator.api.dto.response.SoilRegionResponse;
import com.safralogic.backend.modules.agrocalculator.api.dto.request.SmpLimingRequest;
import com.safralogic.backend.modules.agrocalculator.api.dto.response.SmpLimingResponse;
import com.safralogic.backend.modules.agrocalculator.domain.enums.Boletim100GypsumCrop;
import com.safralogic.backend.modules.agrocalculator.domain.enums.SoilRegion;
import com.safralogic.backend.modules.agrocalculator.application.facade.AgroCalculatorModuleFacade;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;
import com.safralogic.backend.modules.agrocalculator.domain.enums.LimingCrop;
import com.safralogic.backend.shared.exception.dto.AdvancedErrorResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Calculadora agronômica: cálculos puros sobre os teores de um laudo, sem
 * persistência. Toda resposta traz o manual que sustenta a conta.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/agro-calculations")
@RequiredArgsConstructor
@Tag(name = "Agro Calculations", description = "Calculadora agronômica a partir dos dados da análise de solo")
public class AgroCalculationController {

    private final AgroCalculatorModuleFacade facade;

    @PostMapping("/soil-fertility-indices")
    @Operation(summary = "Índices do complexo sortivo", description = """
            Calcula soma de bases, CTC efetiva, CTC total, saturação por bases (V%) e saturação por
            alumínio (m%) a partir dos teores do laudo. Quando o laudo não informa o alumínio
            trocável, a CTC efetiva e o m% voltam nulos em vez de zero.
            """)
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Índices calculados"),
            @ApiResponse(responseCode = "400", description = "Teores inválidos ou CTC total igual a zero", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
    })
    public ResponseEntity<SoilFertilityIndicesResponse> calculateSoilFertilityIndices(
            @RequestBody @Valid SoilSampleRequest request) {

        log.debug("Calculando índices do complexo sortivo. unidade={}", request.unit());
        return ResponseEntity.ok(
                SoilFertilityIndicesResponse.from(facade.calculateFertilityIndices(request.toDomain())));
    }

    @PostMapping("/cation-balance")
    @Operation(summary = "Balanço de cátions", description = """
            Relações Ca/Mg, Ca/K, Mg/K e (Ca+Mg)/K e participação de Ca, Mg e K na CTC a pH 7,0
            (100 x cátion / T), cada uma com a interpretação e a faixa adequada usada
            (Lopes & Guilherme, Boletim Técnico 2, ANDA). Quando Mg ou K é zero, a relação
            correspondente volta nula com o motivo, sem erro.
            """)
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Balanço calculado"),
            @ApiResponse(responseCode = "400", description = "Teores inválidos ou CTC total igual a zero", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
    })
    public ResponseEntity<CationBalanceResponse> calculateCationBalance(
            @RequestBody @Valid SoilSampleRequest request) {

        log.debug("Calculando balanço de cátions. unidade={}", request.unit());
        return ResponseEntity.ok(
                CationBalanceResponse.from(facade.calculateCationBalance(request.toDomain())));
    }

    @PostMapping("/liming-smp")
    @Operation(summary = "Necessidade de calagem pelo índice SMP (RS e SC)", description = """
            Método oficial do Rio Grande do Sul e de Santa Catarina: a dose vem da Tabela 5.2
            do Manual de Calagem e Adubação RS/SC (11. ed., 2016), indexada pelo índice SMP e pelo pH em
            água desejado, e é corrigida pelo PRNT do calcário disponível.
            Informe a UF da propriedade para receber o aviso quando o método não for o da região.
            """)
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Dose de calcário calculada"),
            @ApiResponse(responseCode = "400", description = "Índice SMP fora da faixa possível (3,0 a 8,0) ou dados inválidos", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
    })
    public ResponseEntity<SmpLimingResponse> calculateSmpLiming(
            @RequestBody @Valid SmpLimingRequest request) {

        log.debug("Calagem pelo SMP. indice={}, pH alvo={}", request.smpIndex(), request.targetPh());
        return ResponseEntity.ok(SmpLimingResponse.from(
                facade.calculateSmpLiming(request.toDomain()),
                SoilRegion.ofUf(request.stateUf())));
    }

    @PostMapping("/liming")
    @Operation(summary = "Necessidade de calagem", description = """
            Método da saturação por bases: NC (t/ha) = T x (V2 - V1) / 100 x 100/PRNT.
            Devolve dose zero quando a saturação atual já alcança a desejada.
            """)
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Dose de calcário calculada"),
            @ApiResponse(responseCode = "400", description = "Dados inválidos para o cálculo", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
    })
    public ResponseEntity<LimingRequirementResponse> calculateLimingRequirement(
            @RequestBody @Valid LimingRequirementRequest request) {

        log.debug("Calculando calagem. V2={}, PRNT={}", request.targetBaseSaturation(), request.limestonePrnt());
        return ResponseEntity.ok(
                LimingRequirementResponse.from(
                        facade.calculateLimingRequirement(request.toDomain()),
                        SoilRegion.ofUf(request.stateUf())));
    }

    @PostMapping("/liming-aluminum-calcium-magnesium")
    @Operation(summary = "Necessidade de calagem pelo Al e Ca+Mg (Minas Gerais)", description = """
            Método da 5ª Aproximação (CFSEMG, 1999): NC = Y x [Al - (mt x t / 100)] + [X - (Ca + Mg)],
            cada parcela no mínimo zero. O Y vem do quadro do manual pelo P-remanescente ou pela
            argila; o mt e o X vêm da cultura do Quadro 8.1 (GET /liming-crops) ou são informados.
            Exige o alumínio trocável separado no laudo. Informe a UF da propriedade para receber o
            aviso quando o método não for um dos da região.
            """)
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Dose de calcário calculada"),
            @ApiResponse(responseCode = "400", description = "Dados inválidos: sem Al trocável, sem argila nem P-remanescente, sem mt ou X, cultura desconhecida ou valores fora da faixa", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
    })
    public ResponseEntity<AluminumCalciumMagnesiumLimingResponse> calculateAluminumCalciumMagnesiumLiming(
            @RequestBody @Valid AluminumCalciumMagnesiumLimingRequest request) {

        log.debug("Calagem pelo Al e Ca+Mg. cultura={}, PRNT={}", request.crop(), request.limestonePrnt());
        return ResponseEntity.ok(AluminumCalciumMagnesiumLimingResponse.from(
                facade.calculateAluminumCalciumMagnesiumLiming(request.toDomain()),
                SoilRegion.ofUf(request.stateUf())));
    }

    @GetMapping("/liming-crops")
    @Operation(summary = "Culturas do Quadro 8.1 (Minas Gerais)", description = """
            Lista as culturas da 5ª Aproximação com a saturação por Al tolerada (mt), o Ca+Mg exigido (X),
            a saturação por bases esperada (Ve), o limite de calcário por aplicação e a observação do
            manual. A tela usa para preencher o mt e o X; o agrônomo pode alterá-los.
            """)
    @ApiResponse(responseCode = "200", description = "Culturas do Quadro 8.1, na ordem do manual")
    public ResponseEntity<List<LimingCropResponse>> listLimingCrops() {
        return ResponseEntity.ok(Arrays.stream(LimingCrop.values())
                .map(LimingCropResponse::from)
                .toList());
    }

    @PostMapping("/gypsum")
    @Operation(summary = "Necessidade de gesso agrícola", description = """
            Dose em função do teor de argila (50 x argila% para anuais, 75 x argila% para perenes).
            A indicação depende da camada subsuperficial: sem esse dado a resposta é UNDETERMINED,
            nunca "não precisa".
            """)
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Dose de gesso calculada"),
            @ApiResponse(responseCode = "400", description = "Dados inválidos para o cálculo", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
    })
    public ResponseEntity<GypsumRequirementResponse> calculateGypsumRequirement(
            @RequestBody @Valid GypsumRequirementRequest request) {

        log.debug("Calculando gessagem. ciclo={}, argila={}", request.cropCycleType(), request.clayContent());
        return ResponseEntity.ok(
                GypsumRequirementResponse.from(
                        facade.calculateGypsumRequirement(request.toDomain()),
                        SoilRegion.ofUf(request.stateUf())));
    }

    @PostMapping("/gypsum-boletim-100")
    @Operation(summary = "Necessidade de gesso agrícola pelo Boletim 100 (São Paulo)", description = """
            Dose pelo Boletim 100 do IAC: NG (kg/ha) = 6 x argila (g/kg). A indicação vem da camada de
            20-40 cm: cálcio abaixo de 4 mmolc/dm3 ou saturação por alumínio acima de 40% (50% no café
            e na alfafa). Sem esses dados a resposta é UNDETERMINED, nunca "não precisa".
            """)
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Dose de gesso calculada"),
            @ApiResponse(responseCode = "400", description = "Dados inválidos para o cálculo", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
    })
    public ResponseEntity<GypsumRequirementResponse> calculateBoletim100Gypsum(
            @RequestBody @Valid Boletim100GypsumRequest request) {

        log.debug("Calculando gessagem pelo Boletim 100. cultura={}, argila={}", request.crop(), request.clayContent());
        return ResponseEntity.ok(GypsumRequirementResponse.from(
                facade.calculateBoletim100Gypsum(request.toDomain()),
                SoilRegion.ofUf(request.stateUf())));
    }

    @GetMapping("/gypsum-boletim-100-crops")
    @Operation(summary = "Culturas do Boletim 100 com limite próprio para o gesso", description = """
            Lista as culturas que o Boletim 100 trata à parte na indicação do gesso, com a saturação por
            alumínio acima da qual ele é indicado. O cálcio (4 mmolc/dm3) e a dose são os mesmos em todas.
            """)
    @ApiResponse(responseCode = "200", description = "Culturas, o critério geral primeiro")
    public ResponseEntity<List<Boletim100GypsumCropResponse>> listBoletim100GypsumCrops() {
        return ResponseEntity.ok(Arrays.stream(Boletim100GypsumCrop.values())
                .map(Boletim100GypsumCropResponse::from)
                .toList());
    }

    @GetMapping("/regions/{uf}")
    @Operation(summary = "Região de manual da UF", description = """
            Diz a qual região de manual a UF pertence, qual método de calagem o manual dela indica
            como padrão (SMP no RS e em SC; saturação por bases no Cerrado, em SP e em MG), quais
            outros ele aceita (MG também indica o Al e Ca+Mg) e qual método de gesso vale nela
            (Boletim 100 em SP; Circular Técnica 32 no Cerrado e em MG). A tela usa para sugerir
            o método; a regra fica só no backend.
            """)
    @ApiResponse(responseCode = "200", description = "Região da UF; UNDEFINED quando fora das listas")
    public ResponseEntity<SoilRegionResponse> regionOf(@PathVariable String uf) {
        return ResponseEntity.ok(SoilRegionResponse.from(SoilRegion.ofUf(uf)));
    }

    @GetMapping("/crop-defaults")
    @Operation(summary = "Alvo da calagem e cultura do gesso pela cultura do talhão", description = """
            Diz o que a cultura cadastrada no talhão preenche na calculadora, pelo manual da região da UF:
            o pH de referência no RS e em SC (Tabela 5.1, 2016), o V2 em SP (Boletim 100, 1996) e no
            Cerrado (só a soja, Circular Técnica 33) e a linha do Quadro 8.1 em MG; e, para o gesso, o
            ciclo da Circular Técnica 32 e a cultura do Boletim 100. Cada valor vem com a fonte; quando o
            manual não dá valor sem condição, vem o motivo. A cultura é texto livre: reconhecida sem
            acento e sem caixa, nunca por aproximação. O PRNT nunca é preenchido.
            """)
    @ApiResponse(responseCode = "200", description = "Valores com a fonte, ou o motivo de não preencher")
    public ResponseEntity<CropDefaultsResponse> cropDefaults(@RequestParam(required = false) String uf,
            @RequestParam(required = false) String crop) {
        return ResponseEntity.ok(CropDefaultsResponse.from(facade.resolveCropDefaults(SoilRegion.ofUf(uf), crop)));
    }

    @GetMapping("/methods")
    @Operation(summary = "Métodos e manuais utilizados", description = """
            Lista os cálculos disponíveis com fórmula, fonte bibliográfica e premissas, para o
            agrônomo conferir a metodologia antes de usar os resultados.
            """)
    @ApiResponse(responseCode = "200", description = "Métodos disponíveis")
    public ResponseEntity<List<MethodReferenceResponse>> listMethods() {
        return ResponseEntity.ok(Arrays.stream(AgronomicMethod.values())
                .map(MethodReferenceResponse::from)
                .toList());
    }
}
