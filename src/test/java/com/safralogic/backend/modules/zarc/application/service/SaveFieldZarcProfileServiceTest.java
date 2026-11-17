package com.safralogic.backend.modules.zarc.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.field.domain.dto.FieldSummary;
import com.safralogic.backend.modules.field.domain.enums.FieldErrorCode;
import com.safralogic.backend.modules.zarc.domain.model.PlantingManagement;
import com.safralogic.backend.modules.zarc.domain.model.ZarcFieldProfile;
import com.safralogic.backend.modules.zarc.domain.port.ZarcFieldProfileWriter;
import java.util.Optional;

@ExtendWith(MockitoExtension.class)
class SaveFieldZarcProfileServiceTest {

    @Mock
    private FieldZarcContextResolver contextResolver;
    @Mock
    private ZarcFieldProfileWriter profilePort;

    @InjectMocks
    private SaveFieldZarcProfileService service;

    @Test
    @DisplayName("Talhão de outra conta: 404 e o perfil não é gravado")
    void execute_otherOwner_lancaNotFoundESemGravar() {
        when(contextResolver.resolve(7L, "user-b")).thenThrow(
                new FieldNotFoundException(FieldErrorCode.FIELD_NOT_FOUND, "Talhão não encontrado", 7L));

        assertThrows(FieldNotFoundException.class,
                () -> service.execute(7L, "user-b", new ZarcFieldProfile(PlantingManagement.SEQUEIRO, 1)));
        verify(profilePort, never()).save(any(), any(), any());
    }

    @Test
    @DisplayName("Grava depois de conferir o dono e devolve o perfil; repetir deixa o mesmo estado")
    void execute_ownerConferido_gravaOProfile() {
        when(contextResolver.resolve(7L, "user-a"))
                .thenReturn(new FieldZarcContext(new FieldSummary(7L, 3L, "Soja"), Optional.empty()));
        ZarcFieldProfile profile = new ZarcFieldProfile(PlantingManagement.IRRIGADO, 2);

        assertEquals(profile, service.execute(7L, "user-a", profile));
        assertEquals(profile, service.execute(7L, "user-a", profile));

        verify(profilePort, org.mockito.Mockito.times(2)).save(7L, profile, "user-a");
    }
}
