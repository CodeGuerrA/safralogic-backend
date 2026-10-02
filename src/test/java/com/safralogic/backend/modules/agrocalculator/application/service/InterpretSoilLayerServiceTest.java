package com.safralogic.backend.modules.agrocalculator.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import com.safralogic.backend.modules.agrocalculator.domain.enums.InterpretationStatus;
import com.safralogic.backend.modules.agrocalculator.domain.enums.InterpretationUnit;
import com.safralogic.backend.modules.agrocalculator.domain.enums.InterpretedAttribute;
import com.safralogic.backend.modules.agrocalculator.domain.enums.SoilRegion;
import com.safralogic.backend.modules.agrocalculator.domain.model.AttributeInterpretation;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilInterpretation;
import com.safralogic.backend.modules.agrocalculator.domain.service.SoilFertilityIndicesCalculator;
import com.safralogic.backend.modules.agrocalculator.domain.service.SoilInterpretationService;
import com.safralogic.backend.modules.farm.application.facade.FarmModuleFacade;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.field.application.facade.FieldModuleFacade;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.soilanalysis.application.exception.SoilAnalysisBusinessException;
import com.safralogic.backend.modules.soilanalysis.application.facade.SoilAnalysisModuleFacade;
import com.safralogic.backend.modules.soilanalysis.application.service.FindSoilAnalysisLayerService.LayerWithReport;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysisLayer;
import com.safralogic.backend.modules.soilanalysis.domain.enums.EditableLayerField;
import com.safralogic.backend.modules.soilanalysis.domain.enums.NutrientExtractor;
import com.safralogic.backend.modules.soilanalysis.domain.enums.LayerReadingUnit;
import com.safralogic.backend.modules.soilanalysis.domain.model.LayerReading;

/**
 * Classes de uma camada do laudo (INT-01): a região sai da UF da fazenda do laudo, a cultura do
 * talhão da amostra (EXT-09) e o K do número impresso, como a revisão o guarda.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class InterpretSoilLayerServiceTest {

    private static final String USER = "agronomo-1";

    @Mock private SoilAnalysisModuleFacade soilAnalysisFacade;
    @Mock private FieldModuleFacade fieldFacade;
    @Mock private FarmModuleFacade farmFacade;

    private InterpretSoilLayerService service;

    private static BigDecimal d(String value) {
        return new BigDecimal(value);
    }

    private static SoilAnalysisLayer.SoilAnalysisLayerBuilder camada(long id) {
        return SoilAnalysisLayer.builder().id(id).soilAnalysisId(14L).rowIndex(0)
                .calcium(d("1.95")).magnesium(d("0.74")).potassium(d("0.2404")).aluminum(d("0.31"))
                .potentialAcidity(d("5.8"));
    }

    private void laudo(String uf, String cultura, List<SoilAnalysisLayer> camadas) {
        when(soilAnalysisFacade.listLayers(14L, USER)).thenReturn(camadas);
        SoilAnalysis report = SoilAnalysis.builder().id(14L).fieldId(1L).fileName("laudo.pdf").build();
        for (SoilAnalysisLayer camada : camadas) {
            when(soilAnalysisFacade.findLayer(camada.getId(), USER)).thenReturn(new LayerWithReport(camada, report));
        }
        when(fieldFacade.findFieldById(1L, USER))
                .thenReturn(Field.builder().id(1L).farmId(3L).currentCrop(cultura).build());
        when(farmFacade.findFarmById(3L, USER)).thenReturn(Farm.builder().id(3L).state(uf).build());
    }

    private static AttributeInterpretation atributo(SoilInterpretation result, InterpretedAttribute attribute) {
        return result.attributes().stream().filter(a -> a.attribute() == attribute).findFirst().orElseThrow();
    }

    @BeforeEach
    void setUp() {
        service = new InterpretSoilLayerService(soilAnalysisFacade, fieldFacade, farmFacade,
                new SoilInterpretationService(new SoilFertilityIndicesCalculator()));
    }

    @Test
    void cerrado_usaARegiaoDaFazendaEOKImpresso() {
        // AGROLAB: K impresso 94 mg/dm3, guardado como 0,2404 cmolc. T = 8,73: coluna de CTC ≥ 4.
        laudo("GO", "Soja", List.of(camada(11L).depthFromCm(0).depthToCm(20)
                .readings(Map.of(EditableLayerField.POTASSIUM, new LayerReading(d("94"), LayerReadingUnit.MG_DM3)))
                .build()));

        SoilInterpretation result = service.interpret(14L, 11L, USER);

        assertThat(result.region()).isEqualTo(SoilRegion.CERRADO);
        AttributeInterpretation k = atributo(result, InterpretedAttribute.POTASSIUM);
        assertThat(k.value()).isEqualByComparingTo("94");
        assertThat(k.unit()).isEqualTo(InterpretationUnit.MG_DM3);
        assertThat(k.className()).isEqualTo("Alto");
        assertThat(k.assumptions()).noneMatch(text -> text.contains("convertido"));
        assertThat(atributo(result, InterpretedAttribute.CALCIUM).className()).isEqualTo("Adequado");
    }

    @Test
    void cerrado_oSDaCamada0a20UsaAMediaComA20a40DoMesmoLaudo() {
        laudo("GO", "Soja", List.of(camada(11L).depthFromCm(0).depthToCm(20).sulfur(d("6"))
                .phosphorus(d("8.6")).phosphorusMethod(NutrientExtractor.MEHLICH_1).clayPercent(d("42")).build(),
                camada(12L).rowIndex(1).depthFromCm(20).depthToCm(40).sulfur(d("14")).build()));

        SoilInterpretation result = service.interpret(14L, 11L, USER);

        AttributeInterpretation s = atributo(result, InterpretedAttribute.SULFUR);
        assertThat(s.value()).isEqualByComparingTo("10");
        assertThat(s.className()).isEqualTo("Alto");
        // AGROLAB: P 8,6 por Mehlich-1 com argila 42 % cai em 8,1 a 12,0 da Tabela 6: Adequado.
        assertThat(atributo(result, InterpretedAttribute.PHOSPHORUS).className()).isEqualTo("Adequado");
    }

    @Test
    void camadaDeOutroLaudo_e404() {
        SoilAnalysisLayer deOutroLaudo = camada(11L).soilAnalysisId(99L).build();
        when(soilAnalysisFacade.findLayer(11L, USER)).thenReturn(new LayerWithReport(deOutroLaudo,
                SoilAnalysis.builder().id(99L).fieldId(1L).build()));

        assertThatThrownBy(() -> service.interpret(14L, 11L, USER))
                .isInstanceOf(SoilAnalysisBusinessException.class);
    }

    @Test
    void amostraLigada_usaACulturaDoTalhaoDela() {
        // RS, batata (Grupo 1): K 60 mg com T até 7,5 é Baixo na Tabela 6.8 (seria Médio no Grupo 2).
        SoilAnalysisLayer ligada = camada(11L).calcium(d("1")).magnesium(d("0")).potassium(d("0.1535"))
                .aluminum(null).potentialAcidity(d("6")).fieldId(2L).sampleLabel("A1")
                .readings(Map.of(EditableLayerField.POTASSIUM, new LayerReading(d("60"), LayerReadingUnit.MG_DM3)))
                .build();
        laudo("RS", "Soja", List.of(ligada, camada(12L).rowIndex(1).sampleLabel("A2").build()));
        when(fieldFacade.findFieldById(2L, USER))
                .thenReturn(Field.builder().id(2L).farmId(3L).currentCrop("Batata").build());

        AttributeInterpretation k = atributo(service.interpret(14L, 11L, USER), InterpretedAttribute.POTASSIUM);

        assertThat(k.className()).isEqualTo("Baixo");
        assertThat(k.source()).contains("Tabela 6.8");
    }

    @Test
    void amostraSemLigacaoEmLaudoDeVariasAmostras_naoPresumeACultura() {
        laudo("RS", "Soja", List.of(camada(11L).sampleLabel("A1").build(),
                camada(12L).rowIndex(1).sampleLabel("A2").build()));

        SoilInterpretation result = service.interpret(14L, 11L, USER);

        // A região é a da fazenda do laudo (as amostras são da mesma fazenda); a cultura, não.
        assertThat(result.region()).isEqualTo(SoilRegion.SOUTH);
        assertThat(atributo(result, InterpretedAttribute.CALCIUM).status()).isEqualTo(InterpretationStatus.AVAILABLE);
        AttributeInterpretation k = atributo(result, InterpretedAttribute.POTASSIUM);
        assertThat(k.status()).isEqualTo(InterpretationStatus.NOT_AVAILABLE);
        assertThat(k.reason()).contains("cultura");
    }
}
