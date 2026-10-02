package com.safralogic.backend.modules.reports.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.agrocalculator.application.document.SoilCalculationDocument;
import com.safralogic.backend.modules.agrocalculator.application.facade.SoilCalculationExportFacade;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;
import com.safralogic.backend.modules.farm.application.facade.FarmModuleFacade;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.application.facade.FieldModuleFacade;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.enums.FieldErrorCode;
import com.safralogic.backend.modules.producer.application.facade.ProducerModuleFacade;
import com.safralogic.backend.modules.producer.domain.entity.Producer;

/**
 * Exportação do cálculo (CALC-11): o cabeçalho sai do cadastro do dono (talhão, fazenda,
 * produtor), o nome do arquivo nunca leva texto do usuário e a posse é conferida pela
 * facade do histórico antes de qualquer coisa.
 */
@ExtendWith(MockitoExtension.class)
class ExportSoilCalculationServiceTest {

    @Mock private SoilCalculationExportFacade exportFacade;
    @Mock private FieldModuleFacade fieldFacade;
    @Mock private FarmModuleFacade farmFacade;
    @Mock private ProducerModuleFacade producerFacade;
    @Mock private SoilCalculationPdf pdf;

    private ExportSoilCalculationService service;

    private final SoilCalculationDocument document = new SoilCalculationDocument(10L, 7L,
            AgronomicMethod.LIMING_SMP_INDEX, "Calagem pelo índice SMP", "f", "s", List.of(), null,
            LocalDateTime.of(2026, 9, 29, 14, 30), List.of(), List.of(), List.of(), List.of());

    @BeforeEach
    void setUp() {
        service = new ExportSoilCalculationService(exportFacade, fieldFacade, farmFacade, producerFacade, pdf,
                new SoilCalculationCsv());
    }

    @Test
    void pdf_headerComesFromTheOwnersRecords() throws Exception {
        when(exportFacade.findCalculationDocument(10L, "user-1")).thenReturn(document);
        when(fieldFacade.findFieldById(7L, "user-1")).thenReturn(Field.builder().id(7L).farmId(3L)
                .identification("Talhão 01").area(new BigDecimal("120.5")).currentCrop("Soja").build());
        when(farmFacade.findFarmById(3L, "user-1")).thenReturn(Farm.builder().id(3L).name("Fazenda Boa Vista")
                .city("Uberaba").state("MG").producerId(5L).build());
        when(producerFacade.findProducerById(5L, "user-1")).thenReturn(Producer.builder().name("José Pereira").build());
        when(pdf.generate(eq(document), any())).thenReturn(new byte[] { 1 });

        ExportSoilCalculationService.ExportedFile file = service.pdf(10L, "user-1", "Carlos Garcia");

        ArgumentCaptor<SoilCalculationPdf.Header> header = ArgumentCaptor.forClass(SoilCalculationPdf.Header.class);
        verify(pdf).generate(eq(document), header.capture());
        assertThat(header.getValue().producerName()).isEqualTo("José Pereira");
        assertThat(header.getValue().farmLocation()).isEqualTo("Uberaba/MG");
        assertThat(header.getValue().fieldArea()).isEqualTo("120,5 ha");
        assertThat(header.getValue().crop()).isEqualTo("Soja");
        assertThat(header.getValue().issuedBy()).isEqualTo("Carlos Garcia");
        assertThat(file.fileName()).isEqualTo("recomendacao-calculo-10.pdf");
    }

    @Test
    void csv_ofAnotherUsersField_isRefusedBeforeReading() {
        when(exportFacade.listCalculationDocuments(8L, "outro"))
                .thenThrow(new FieldNotFoundException(FieldErrorCode.FIELD_NOT_FOUND, "Talhão não encontrado", 8L));

        assertThatThrownBy(() -> service.csv(8L, "outro")).isInstanceOf(FieldNotFoundException.class);
        verify(fieldFacade, never()).findFieldById(any(), any());
    }

    @Test
    void csv_isNamedByTheFieldId() {
        when(exportFacade.listCalculationDocuments(7L, "user-1")).thenReturn(List.of(document));

        ExportSoilCalculationService.ExportedFile file = service.csv(7L, "user-1");

        assertThat(file.fileName()).isEqualTo("calculos-talhao-7.csv");
        assertThat(new String(file.content(), StandardCharsets.UTF_8)).contains("Calagem pelo índice SMP");
    }
}
