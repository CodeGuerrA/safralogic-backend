package com.safralogic.backend.modules.producer.application.facade;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import com.safralogic.backend.modules.producer.domain.dto.response.ProducerResponseDetails;
import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.producer.application.service.FindAllProducerDetailsService;
import com.safralogic.backend.modules.producer.application.service.FindProducerService;
import com.safralogic.backend.modules.producer.application.service.ListProducerService;
import com.safralogic.backend.modules.producer.application.service.SearchProducerService;

class ProducerQueryFacadeTest {

    private final SearchProducerService searchPort = mock(SearchProducerService.class);
    private final FindAllProducerDetailsService listPort = mock(FindAllProducerDetailsService.class);
    private final ListProducerService page = mock(ListProducerService.class);
    private final FindProducerService one = mock(FindProducerService.class);
    private final ProducerQueryFacade facade = new ProducerQueryFacade(searchPort, listPort, page, one);

    @Test
    void findProducersByName_asksTheServiceWithTheOwner() {
        List<Producer> found = List.of(Producer.builder().id(1L).name("Ana Lima").build());
        when(searchPort.execute("kc-dono", "Lima")).thenReturn(found);

        assertThat(facade.findProducersByName("kc-dono", "Lima")).isSameAs(found);
    }

    @Test
    void listProducerDetails_asksTheServiceWithTheOwner() {
        List<ProducerResponseDetails> details = List.of();
        when(listPort.execute("kc-dono")).thenReturn(details);

        assertThat(facade.listProducerDetails("kc-dono")).isSameAs(details);
    }

    @Test
    void findProducersByName_ofAnotherUser_seesNothingOfTheOwner() {
        when(searchPort.execute("kc-outro", "Lima")).thenReturn(List.of());

        assertThat(facade.findProducersByName("kc-outro", "Lima")).isEmpty();
    }

    @Test
    void listProducers_asksForTheFirstPageOfTheOwnerWithTheLimit() {
        Producer producer = Producer.builder().id(1L).name("Ana Lima").build();
        when(page.execute("kc-dono", PageRequest.of(0, 5))).thenReturn(new PageImpl<>(List.of(producer)));
        when(page.execute("kc-outro", PageRequest.of(0, 5))).thenReturn(new PageImpl<>(List.of()));

        assertThat(facade.listProducers("kc-dono", 5)).containsExactly(producer);
        assertThat(facade.listProducers("kc-outro", 5)).isEmpty();
    }

    @Test
    void findProducerById_asksTheServiceWithTheOwner_soAnotherUserIsRefused() {
        Producer producer = Producer.builder().id(1L).name("Ana Lima").build();
        when(one.execute(1L, "kc-dono")).thenReturn(producer);
        when(one.execute(1L, "kc-outro")).thenThrow(new IllegalStateException("not the owner"));

        assertThat(facade.findProducerById(1L, "kc-dono")).isSameAs(producer);
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> facade.findProducerById(1L, "kc-outro"))
                .isInstanceOf(IllegalStateException.class);
    }
}
