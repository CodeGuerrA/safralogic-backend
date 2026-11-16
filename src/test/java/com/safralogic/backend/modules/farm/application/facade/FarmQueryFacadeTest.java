package com.safralogic.backend.modules.farm.application.facade;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import com.safralogic.backend.modules.farm.domain.dto.response.FarmResponseDetails;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.farm.application.service.FindFarmService;
import com.safralogic.backend.modules.farm.application.service.FindFarmsByUserIdService;
import com.safralogic.backend.modules.farm.application.service.ListFarmService;
import com.safralogic.backend.modules.farm.application.service.SearchFarmByNameService;

class FarmQueryFacadeTest {

    private final SearchFarmByNameService search = mock(SearchFarmByNameService.class);
    private final FindFarmsByUserIdService list = mock(FindFarmsByUserIdService.class);
    private final ListFarmService page = mock(ListFarmService.class);
    private final FindFarmService one = mock(FindFarmService.class);
    private final FarmQueryFacade facade = new FarmQueryFacade(search, list, page, one);

    @Test
    void searchFarmsByName_asksTheServiceWithTheOwner() {
        List<Farm> found = List.of(Farm.builder().id(1L).name("Esperança").build());
        when(search.execute("Esper", "kc-dono")).thenReturn(found);

        assertThat(facade.searchFarmsByName("Esper", "kc-dono")).isSameAs(found);
    }

    @Test
    void listFarmDetails_asksTheServiceWithTheOwner() {
        List<FarmResponseDetails> details = List.of();
        when(list.execute("kc-dono")).thenReturn(details);

        assertThat(facade.listFarmDetails("kc-dono")).isSameAs(details);
    }

    @Test
    void searchFarmsByName_ofAnotherUser_seesNothingOfTheOwner() {
        when(search.execute("Esper", "kc-dono")).thenReturn(List.of(Farm.builder().id(1L).name("Esperança").build()));
        when(search.execute("Esper", "kc-outro")).thenReturn(List.of());

        assertThat(facade.searchFarmsByName("Esper", "kc-outro")).isEmpty();
    }

    @Test
    void listFarms_asksForTheFirstPageOfTheOwnerWithTheLimit() {
        Farm farm = Farm.builder().id(1L).name("Esperança").build();
        when(page.execute(null, "kc-dono", PageRequest.of(0, 5))).thenReturn(new PageImpl<>(List.of(farm)));
        when(page.execute(null, "kc-outro", PageRequest.of(0, 5))).thenReturn(new PageImpl<>(List.of()));

        assertThat(facade.listFarms("kc-dono", 5)).containsExactly(farm);
        assertThat(facade.listFarms("kc-outro", 5)).isEmpty();
    }

    @Test
    void findFarmById_asksTheServiceWithTheOwner_soAnotherUserIsRefused() {
        Farm farm = Farm.builder().id(1L).name("Esperança").build();
        when(one.execute(1L, "kc-dono")).thenReturn(farm);
        when(one.execute(1L, "kc-outro")).thenThrow(new IllegalStateException("not the owner"));

        assertThat(facade.findFarmById(1L, "kc-dono")).isSameAs(farm);
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> facade.findFarmById(1L, "kc-outro"))
                .isInstanceOf(IllegalStateException.class);
    }
}
