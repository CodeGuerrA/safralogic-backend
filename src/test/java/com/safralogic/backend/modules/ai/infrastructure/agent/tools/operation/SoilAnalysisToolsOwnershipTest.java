package com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.PageImpl;

import com.safralogic.backend.modules.ai.infrastructure.agent.worker.core.OcrWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.application.facade.CycleQueryFacade;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.soilanalysis.application.exception.SoilAnalysisNotFoundException;
import com.safralogic.backend.modules.soilanalysis.application.facade.SoilAnalysisModuleFacade;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;

import reactor.core.publisher.Flux;

/**
 * A posse do laudo pelo chat é a da facade do módulo (mesma regra da API): o usuário vem do token, o
 * modelo só informa o id, e laudo de outra conta responde como inexistente antes de qualquer leitura.
 */
@ExtendWith(MockitoExtension.class)
class SoilAnalysisToolsOwnershipTest {

    @Mock private FieldNameResolver fieldNameResolver;
    @Mock private CycleQueryFacade cycleFacade;
    @Mock private SoilAnalysisModuleFacade soilAnalysisFacade;
    @Mock private OcrWorker ocrWorker;
    @Mock private ToolCallEventBus toolCallEventBus;

    @InjectMocks private SoilAnalysisTools tools;

    private static ToolContext contextOf(String userId) {
        return new ToolContext(ExtractUtils.toolContext("req-1", userId));
    }

    @Test
    void extract_ofAnotherUsersReport_isRefused_andNothingIsReadOrSentToTheModel() {
        when(soilAnalysisFacade.findById(42L, "kc-intruso")).thenThrow(new SoilAnalysisNotFoundException(42L));

        assertThatThrownBy(() -> tools.extractSoilAnalysisData(42L, contextOf("kc-intruso")))
                .isInstanceOf(SoilAnalysisNotFoundException.class);

        verify(soilAnalysisFacade).findById(42L, "kc-intruso");
        verifyNoInteractions(ocrWorker);
    }

    @Test
    void extract_ofOwnReport_readsThePdfWithTheTokenUser_andReturnsTheText() {
        SoilAnalysis report = SoilAnalysis.builder().id(42L).fieldId(7L).objectKey("analises/a.pdf").build();
        when(soilAnalysisFacade.findById(42L, "kc-dono")).thenReturn(report);
        when(soilAnalysisFacade.getPdf("analises/a.pdf", "kc-dono")).thenReturn(new ByteArrayInputStream("%PDF".getBytes()));
        when(ocrWorker.extractTextStream(anyString(), anyString(), any(), anyString())).thenReturn(Flux.just("## Lab ", "X"));

        String result = tools.extractSoilAnalysisData(42L, contextOf("kc-dono"));

        assertThat(result).isEqualTo("## Lab X");
        // LGPD: o talhão do laudo segue para a redação cobrir o nome do produtor e da fazenda.
        verify(ocrWorker).extractTextStream(anyString(), eq("application/pdf"),
                eq(7L), eq("kc-dono"));
    }

    @Test
    void list_usesTheCycleOfTheResolvedField_andAsksTheFacadeWithTheTokenUser() {
        Field field = Field.builder().id(7L).identification("Talhão 1").build();
        when(fieldNameResolver.resolve("kc-dono", "Talhão 1"))
                .thenReturn(new FieldNameResolver.Resolution(field, null));
        when(cycleFacade.findActiveCycle(7L, "kc-dono")).thenReturn(Optional.of(Cycle.builder().id(9L).name("Safra").build()));
        when(soilAnalysisFacade.listByCycle(any(), any(Pageable.class), anyString())).thenReturn(new PageImpl<>(List.of()));

        String result = tools.listSoilAnalysesByField("Talhão 1", contextOf("kc-dono"));

        assertThat(result).contains("ainda não tem análise de solo");
        verify(soilAnalysisFacade).listByCycle(9L, Pageable.unpaged(), "kc-dono");
    }
}
