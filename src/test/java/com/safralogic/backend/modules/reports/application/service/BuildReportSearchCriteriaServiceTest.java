package com.safralogic.backend.modules.reports.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.cycle.application.facade.CycleIdSearch;
import com.safralogic.backend.modules.field.application.facade.FieldIdSearch;
import com.safralogic.backend.modules.reports.domain.dto.ReportSearchCriteria;

/** O critério junta o texto e os ids que os módulos donos entregam para o usuário do token, e só os dele. */
class BuildReportSearchCriteriaServiceTest {

    private final FieldIdSearch fieldIdSearch = mock(FieldIdSearch.class);
    private final CycleIdSearch cycleIdSearch = mock(CycleIdSearch.class);
    private final BuildReportSearchCriteriaService service = new BuildReportSearchCriteriaService(fieldIdSearch,
            cycleIdSearch);

    @Test
    void build_termWithMatches_juntaTextoEIdsDosModulosDoDono() {
        when(fieldIdSearch.findOwnedIdsByIdentification("ana", "acai")).thenReturn(List.of(7L));
        when(cycleIdSearch.findOwnedIdsByName("ana", "acai")).thenReturn(List.of(9L, 10L));

        assertThat(service.build("ana", "acai"))
                .isEqualTo(new ReportSearchCriteria("acai", List.of(7L), List.of(9L, 10L)));
    }

    @Test
    void build_ownerWithoutMatches_devolveListasVaziasParaOutroDono() {
        when(fieldIdSearch.findOwnedIdsByIdentification("ana", "acai")).thenReturn(List.of(7L));

        assertThat(service.build("bruno", "acai"))
                .isEqualTo(new ReportSearchCriteria("acai", List.of(), List.of()));
    }
}
