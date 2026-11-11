package com.safralogic.backend.modules.visit.infrastructure.repository.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.safralogic.backend.modules.agrilibrary.infrastructure.repository.mapper.AgriculturalLibraryPersistenceMapperImpl;
import com.safralogic.backend.modules.storage.domain.port.StorageUploadPort;
import com.safralogic.backend.modules.visit.application.service.UploadVisitPhotoService;
import com.safralogic.backend.modules.visit.application.validator.VisitPhotoValidator;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.enums.VisitStatus;
import com.safralogic.backend.modules.visit.infrastructure.repository.VisitRepository;
import com.safralogic.backend.modules.visit.infrastructure.repository.mapper.VisitDiagnosticItemPersistenceMapperImpl;
import com.safralogic.backend.modules.visit.infrastructure.repository.mapper.VisitPersistenceMapperImpl;
import com.safralogic.backend.shared.sync.IfMatchPrecondition;
import com.safralogic.backend.shared.sync.SyncTestSupport;

/**
 * Dois envios de foto ao mesmo tempo para a mesma visita (dois aparelhos): cada um lia a lista, somava a
 * sua foto e gravava a lista inteira, e a do outro sumia (a foto ficava órfã no storage). Com a leitura
 * travada e a gravação na mesma transação, o segundo espera o primeiro e soma à lista já gravada.
 */
@DataJpaTest
@Import({ UploadVisitPhotoService.class, VisitQueryAdapter.class, VisitPersistenceAdapter.class,
        VisitPersistenceMapperImpl.class, VisitDiagnosticItemPersistenceMapperImpl.class,
        AgriculturalLibraryPersistenceMapperImpl.class, IfMatchPrecondition.class, VisitPhotoValidator.class,
        ObjectMapper.class })
@Transactional(propagation = Propagation.NOT_SUPPORTED) // a transação é a do serviço, como em produção
class UploadVisitPhotoConcurrencyTest {

    private static final byte[] JPEG = { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 16, 'J', 'F', 'I', 'F' };

    @Autowired private UploadVisitPhotoService service;
    @Autowired private VisitPersistenceAdapter persistence;
    @Autowired private VisitQueryAdapter query;
    @Autowired private VisitRepository repository;
    @Autowired private ObjectMapper objectMapper;
    @MockBean private StorageUploadPort storage;

    @BeforeEach
    void setUp() {
        repository.deleteAll();
        // O envio ao storage demora: alarga a janela entre ler a lista e gravá-la.
        doAnswer(inv -> {
            Thread.sleep(150);
            return null;
        }).when(storage).upload(any(byte[].class), anyString(), anyString());
    }

    @Test
    void twoPhotosSentAtTheSameTime_bothStayOnTheVisit() throws Exception {
        Visit visit = persistence.save(Visit.builder().fieldId(7L).cycleId(5L).title("Visita")
                .date(LocalDate.of(2026, 3, 21)).horaInicio(LocalTime.NOON).usuarioId("ana")
                .status(VisitStatus.OPEN).build());

        SyncTestSupport.sendConcurrently(2, () -> service.execute(visit.getId(),
                new MockMultipartFile("file", "foto.jpg", "image/jpeg", JPEG)));

        List<String> photos = List.of(objectMapper.readValue(
                query.findById(visit.getId()).orElseThrow().getFotos(), String[].class));
        assertThat(photos).hasSize(2).doesNotHaveDuplicates();
    }
}
