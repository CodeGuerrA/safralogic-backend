package com.safralogic.backend.modules.reports.application.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.time.Clock;
import java.util.List;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;

import com.safralogic.backend.modules.farm.application.facade.FarmReader;
import com.safralogic.backend.modules.field.application.facade.FarmFieldPageLister;
import com.safralogic.backend.modules.field.application.facade.FieldIdentificationReader;
import com.safralogic.backend.modules.producer.application.facade.ProducerReader;
import com.safralogic.backend.modules.cycle.application.facade.CycleReader;
import com.safralogic.backend.modules.visit.application.facade.VisitPageLister;
import com.safralogic.backend.modules.operation.application.facade.OperationPageLister;
import com.safralogic.backend.modules.zarc.application.facade.SeasonPlanLookup;
import com.safralogic.backend.modules.cycle.domain.dto.CycleSeasonResult;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.reports.domain.dto.AiReportResponseDTO;
import com.safralogic.backend.modules.reports.domain.dto.GenerateReportDomainRequest;
import com.safralogic.backend.modules.reports.domain.enums.ReportType;
import com.safralogic.backend.modules.storage.domain.port.StorageReadPort;
import com.safralogic.backend.modules.visit.domain.entity.Visit;

/**
 * As chaves de imagem do relatório com IA vêm da resposta do modelo, que lê texto livre do usuário: só vale
 * a foto de uma visita do dono do relatório. Chave de outra conta nunca chega ao storage.
 */
class ReportPdfBuilderAiImagesTest {

    private static final String USER = "user-1";
    private static final String OWN_KEY = "visitas/user-1/foto-propria.png";
    private static final String FOREIGN_KEY = "visitas/user-2/foto-alheia.png";

    private final FarmReader farmFacade = mock(FarmReader.class);
    private final FarmFieldPageLister fieldFacade = mock(FarmFieldPageLister.class);
    private final CycleReader cycleFacade = mock(CycleReader.class);
    private final VisitPageLister visitFacade = mock(VisitPageLister.class);
    private final OperationPageLister operationFacade = mock(OperationPageLister.class);
    private final StorageReadPort storage = mock(StorageReadPort.class);
    private final ReportDataLoader loader = ReportDataLoaders.of(farmFacade, mock(FieldIdentificationReader.class),
            mock(ProducerReader.class), fieldFacade, cycleFacade, visitFacade, operationFacade, mock(SeasonPlanLookup.class));
    private final ReportPdfBuilder builder = new ReportPdfBuilder(storage, Clock.systemUTC());

    @BeforeEach
    void ownedData() throws Exception {
        when(farmFacade.findFarmById(1L, USER)).thenReturn(Farm.builder().id(1L).name("Fazenda Boa").city("Sorriso")
                .state("MT").build());
        when(fieldFacade.listFields(eq(1L), eq(USER), any()))
                .thenReturn(new PageImpl<>(List.of(Field.builder().id(10L).identification("T-01").build())));
        when(cycleFacade.findResult(5L, USER)).thenReturn(new CycleSeasonResult(
                Cycle.builder().id(5L).fieldId(10L).name("Safra 25/26").culture("Soja").build(), null));
        when(visitFacade.listByCycle(eq(5L), any(), eq(USER))).thenReturn(new PageImpl<>(List.of(
                Visit.builder().id(1L).fieldId(10L).photos(List.of(OWN_KEY)).build())));
        when(operationFacade.listByCycle(eq(5L), any(), eq(USER))).thenReturn(new PageImpl<>(List.of()));
        when(storage.getObject(OWN_KEY)).thenAnswer(call -> new ByteArrayInputStream(tinyPng()));
    }

    private static byte[] tinyPng() throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(4, 4, BufferedImage.TYPE_INT_RGB), "png", out);
        return out.toByteArray();
    }

    @Test
    void onlyImagesOfTheOwnersVisitsAreRead_theKeyFromAnotherAccountIsDropped() throws Exception {
        GenerateReportDomainRequest request = GenerateReportDomainRequest.builder().farmId(1L).fieldIds(List.of(10L)).cycleId(5L)
                .type(ReportType.VISIT).useAi(true).build();
        AiReportResponseDTO ai = AiReportResponseDTO.builder().farmSummary("Resumo")
                .imagePaths(List.of(OWN_KEY, FOREIGN_KEY)).build();

        builder.buildAiReport(request, loader.load(request, USER), ai);

        verify(storage).getObject(OWN_KEY);
        verify(storage, never()).getObject(FOREIGN_KEY);
    }
}
