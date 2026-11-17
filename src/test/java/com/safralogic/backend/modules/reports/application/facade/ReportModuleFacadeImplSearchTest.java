package com.safralogic.backend.modules.reports.application.facade;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import com.safralogic.backend.modules.reports.application.exception.ReportSearchTooLongException;
import com.safralogic.backend.modules.reports.application.service.BuildReportSearchCriteriaService;
import com.safralogic.backend.modules.reports.application.service.RequestReportService;
import com.safralogic.backend.modules.reports.domain.dto.ReportSearchCriteria;
import com.safralogic.backend.modules.reports.domain.port.ReportFindPort;
import com.safralogic.backend.modules.reports.domain.port.ReportListPort;
import com.safralogic.backend.modules.storage.domain.port.StorageReadPort;
import com.safralogic.backend.shared.pagination.PageQuery;
import com.safralogic.backend.shared.pagination.PageResult;

/**
 * A busca do histórico: termo aparado, vazio vira "tudo", acima do limite é recusado antes do banco e o critério
 * (com os ids de talhão e de safra) vem do serviço, sempre com o dono do token.
 */
class ReportModuleFacadeImplSearchTest {

    private final ReportListPort listPort = mock(ReportListPort.class);
    private final BuildReportSearchCriteriaService criteriaService = mock(BuildReportSearchCriteriaService.class);
    private final ReportModuleFacade facade = new ReportModuleFacadeImpl(mock(RequestReportService.class),
            mock(ReportFindPort.class), listPort, mock(StorageReadPort.class), criteriaService);
    private final Pageable pageable = PageRequest.of(0, 20);

    @Test
    void listOwned_termWithSpaces_enviaCriterioDoServicoComTermoAparado() {
        when(criteriaService.build("ana", "acai"))
                .thenReturn(new ReportSearchCriteria("acai", List.of(7L), List.of(9L, 10L)));
        when(listPort.listByOwner(eq("ana"), any(), any(PageQuery.class))).thenReturn(new PageResult<>(List.of(), 0));

        facade.listOwned("ana", "  acai ", pageable);

        ArgumentCaptor<ReportSearchCriteria> sent = ArgumentCaptor.forClass(ReportSearchCriteria.class);
        verify(listPort).listByOwner(eq("ana"), sent.capture(), any(PageQuery.class));
        assertThat(sent.getValue()).isEqualTo(new ReportSearchCriteria("acai", List.of(7L), List.of(9L, 10L)));
    }

    @Test
    void listOwned_blankOrMissingTerm_naoFiltraENaoMontaCriterio() {
        when(listPort.listByOwner(eq("ana"), eq((ReportSearchCriteria) null), any(PageQuery.class)))
                .thenReturn(new PageResult<>(List.of(), 0));

        facade.listOwned("ana", null, pageable);
        facade.listOwned("ana", "   ", pageable);

        verify(listPort, times(2)).listByOwner(eq("ana"), eq((ReportSearchCriteria) null), any(PageQuery.class));
        verifyNoInteractions(criteriaService);
    }

    @Test
    void listOwned_termAtTheLimit_aceitaEUmCaractereAMaisRecusa() {
        when(listPort.listByOwner(eq("ana"), any(), any(PageQuery.class))).thenReturn(new PageResult<>(List.of(), 0));

        assertThat(facade.listOwned("ana", "a".repeat(ReportModuleFacade.MAX_SEARCH_LENGTH), pageable)).isEmpty();
        assertThatThrownBy(() -> facade.listOwned("ana", "a".repeat(ReportModuleFacade.MAX_SEARCH_LENGTH + 1), pageable))
                .isInstanceOf(ReportSearchTooLongException.class);
    }

    @Test
    void listOwned_termTooLong_naoChegaAoBancoNemAoServico() {
        assertThatThrownBy(() -> facade.listOwned("ana", "a".repeat(500), pageable))
                .isInstanceOf(ReportSearchTooLongException.class);

        verifyNoInteractions(listPort, criteriaService);
    }
}
