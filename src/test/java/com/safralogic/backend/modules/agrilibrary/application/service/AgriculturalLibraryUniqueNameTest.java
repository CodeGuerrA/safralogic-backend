package com.safralogic.backend.modules.agrilibrary.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.agrilibrary.application.exception.AgriLibraryBusinessException;
import com.safralogic.backend.modules.agrilibrary.domain.dto.CreateAgriLibraryDomainRequest;
import com.safralogic.backend.modules.agrilibrary.domain.dto.UpdateAgriLibraryDomainRequest;
import com.safralogic.backend.modules.agrilibrary.domain.entity.AgriculturalLibrary;
import com.safralogic.backend.modules.agrilibrary.domain.enums.AgriLibraryErrorCode;
import com.safralogic.backend.modules.agrilibrary.domain.enums.AgriculturalLibraryType;
import com.safralogic.backend.modules.agrilibrary.domain.port.FindAgriLibraryPort;
import com.safralogic.backend.modules.agrilibrary.domain.port.SaveAgriLibraryPort;
import com.safralogic.backend.modules.agrilibrary.domain.port.UpdateAgriLibraryPort;

/**
 * Nome repetido (mesmo usuário, sem diferenciar maiúsculas, entre os ativos) é recusado com 409:
 * a busca por nome usada pela visita espera um único item.
 */
@ExtendWith(MockitoExtension.class)
class AgriculturalLibraryUniqueNameTest {

    @Mock
    private SaveAgriLibraryPort savePort;
    @Mock
    private FindAgriLibraryPort findPort;
    @Mock
    private UpdateAgriLibraryPort updatePort;
    @Mock
    private FindAgriculturalLibraryService findService;

    @Test
    void create_withAnExistingName_isRejectedWith409_andSavesNothing() {
        when(findPort.existsActiveByName("kc-dono", "ferrugem", null)).thenReturn(true);
        CreateAgriculturalLibraryService service = new CreateAgriculturalLibraryService(savePort, findPort);

        assertThatThrownBy(() -> service.execute(new CreateAgriLibraryDomainRequest("ferrugem",
                AgriculturalLibraryType.DISEASE, "kc-dono", null)))
                .isInstanceOfSatisfying(AgriLibraryBusinessException.class, e -> {
                    assertThat(e.getAgriLibraryErrorCode()).isEqualTo(AgriLibraryErrorCode.AGRILIBRARY_NAME_ALREADY_EXISTS);
                    assertThat(e.getHttpStatus()).isEqualTo(HttpStatus.CONFLICT);
                });
        verify(savePort, never()).save(any());
    }

    @Test
    void create_withAFreeName_saves() {
        when(findPort.existsActiveByName("kc-dono", "Ferrugem", null)).thenReturn(false);
        when(savePort.save(any())).thenAnswer(i -> i.getArgument(0));
        CreateAgriculturalLibraryService service = new CreateAgriculturalLibraryService(savePort, findPort);

        AgriculturalLibrary created = service.execute(new CreateAgriLibraryDomainRequest("Ferrugem",
                AgriculturalLibraryType.DISEASE, "kc-dono", null));

        assertThat(created.getName()).isEqualTo("Ferrugem");
    }

    @Test
    void update_toTheNameOfAnotherItem_isRejectedWith409() {
        AgriculturalLibrary existing = new AgriculturalLibrary();
        existing.setId(7L);
        existing.setName("Oídio");
        existing.setType(AgriculturalLibraryType.DISEASE);
        when(findService.execute(7L, "kc-dono")).thenReturn(existing);
        when(findPort.existsActiveByName("kc-dono", "Ferrugem", 7L)).thenReturn(true);
        UpdateAgriculturalLibraryService service = new UpdateAgriculturalLibraryService(findService, updatePort,
                findPort);

        assertThatThrownBy(() -> service.execute(new UpdateAgriLibraryDomainRequest(7L, "Ferrugem",
                AgriculturalLibraryType.DISEASE, "kc-dono")))
                .isInstanceOfSatisfying(AgriLibraryBusinessException.class, e -> assertThat(e.getHttpStatus())
                        .isEqualTo(HttpStatus.CONFLICT));
        verify(updatePort, never()).update(any());
    }

    @Test
    void update_keepingItsOwnName_isAccepted() {
        AgriculturalLibrary existing = new AgriculturalLibrary();
        existing.setId(7L);
        existing.setName("Ferrugem");
        existing.setType(AgriculturalLibraryType.DISEASE);
        when(findService.execute(7L, "kc-dono")).thenReturn(existing);
        when(findPort.existsActiveByName("kc-dono", "Ferrugem", 7L)).thenReturn(false);
        when(updatePort.update(any())).thenAnswer(i -> i.getArgument(0));
        UpdateAgriculturalLibraryService service = new UpdateAgriculturalLibraryService(findService, updatePort,
                findPort);

        AgriculturalLibrary updated = service.execute(new UpdateAgriLibraryDomainRequest(7L, "Ferrugem",
                AgriculturalLibraryType.PEST, "kc-dono"));

        assertThat(updated.getType()).isEqualTo(AgriculturalLibraryType.PEST);
    }
}
