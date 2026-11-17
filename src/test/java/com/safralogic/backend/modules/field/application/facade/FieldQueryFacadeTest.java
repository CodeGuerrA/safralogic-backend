package com.safralogic.backend.modules.field.application.facade;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import com.safralogic.backend.modules.field.domain.dto.FieldSummary;
import com.safralogic.backend.modules.field.domain.dto.response.FieldResponseDetails;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.port.FieldIdSearchPort;
import com.safralogic.backend.modules.field.application.service.FindFieldByFarmNameService;
import com.safralogic.backend.modules.field.application.service.FindFieldService;
import com.safralogic.backend.modules.field.application.service.ListFieldService;

class FieldQueryFacadeTest {

    private final FindFieldByFarmNameService listPort = mock(FindFieldByFarmNameService.class);
    private final ListFieldService all = mock(ListFieldService.class);
    private final FieldIdSearchPort idSearchPort = mock(FieldIdSearchPort.class);
    private final FindFieldService find = mock(FindFieldService.class);
    private final FieldQueryFacade facade = new FieldQueryFacade(listPort, all, idSearchPort, find);

    @Test
    void listFieldDetailsByFarmName_asksTheServiceWithTheOwner() {
        List<FieldResponseDetails> details = List.of();
        when(listPort.execute("Esperança", "kc-dono")).thenReturn(details);

        assertThat(facade.listFieldDetailsByFarmName("Esperança", "kc-dono")).isSameAs(details);
    }

    @Test
    void listFieldDetailsByFarmName_ofAnotherUser_seesNothingOfTheOwner() {
        when(listPort.execute("Esperança", "kc-outro")).thenReturn(List.of());

        assertThat(facade.listFieldDetailsByFarmName("Esperança", "kc-outro")).isEmpty();
    }

    @Test
    void listFields_asksForEveryFieldOfTheOwnerOnly() {
        Field field = Field.builder().id(1L).identification("Talhão 1").build();
        when(all.execute(null, "kc-dono", Pageable.unpaged())).thenReturn(new PageImpl<>(List.of(field)));
        when(all.execute(null, "kc-outro", Pageable.unpaged())).thenReturn(new PageImpl<>(List.of()));

        assertThat(facade.listFields("kc-dono")).containsExactly(field);
        assertThat(facade.listFields("kc-outro")).isEmpty();
    }

    @Test
    void findOwnedIdsByIdentification_term_pedeAPortaComODono() {
        when(idSearchPort.findIdsByOwnerAndIdentification("kc-dono", "acai")).thenReturn(List.of(7L));

        assertThat(facade.findOwnedIdsByIdentification("kc-dono", "acai")).containsExactly(7L);
        assertThat(facade.findOwnedIdsByIdentification("kc-outro", "acai")).isEmpty();
    }

    @Test
    void findFieldById_asksTheServiceWithTheOwner() {
        Field field = Field.builder().id(7L).farmId(3L).currentCrop("Soja").build();
        when(find.execute(7L, "kc-dono")).thenReturn(field);

        assertThat(facade.findFieldById(7L, "kc-dono")).isEqualTo(new FieldSummary(7L, 3L, "Soja"));
    }
}
