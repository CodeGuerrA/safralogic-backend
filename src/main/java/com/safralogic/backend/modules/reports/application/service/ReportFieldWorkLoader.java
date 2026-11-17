package com.safralogic.backend.modules.reports.application.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.cycle.application.facade.CycleReader;
import com.safralogic.backend.modules.cycle.domain.dto.CycleSeasonResult;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.field.application.facade.FarmFieldPageLister;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.operation.application.facade.OperationPageLister;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.enums.OperationStatus;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;
import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.reports.domain.dto.GenerateReportDomainRequest;
import com.safralogic.backend.modules.visit.application.facade.VisitPageLister;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.zarc.application.facade.SeasonPlanLookup;
import com.safralogic.backend.modules.zarc.domain.dto.ZarcSeasonPlan;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Carrega o trabalho de campo que o PDF imprime (safra, talhões, visitas, operações e o plano do ZARC), sempre
 * filtrado pelo que é do usuário. Só lê e confere posse: o desenho do documento é do ReportPdfBuilder e a
 * fazenda e o produtor são do {@link ReportPartiesLoader}.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReportFieldWorkLoader {

    /**
     * Paginação da carga de dados. Não é um teto de conteúdo: o laço percorre
     * todas as páginas até acabar. MAX_PAGES existe só como freio contra laço
     * infinito, e quando ele corta o fato é logado — relatório truncado em
     * silêncio é documento falso.
     */
    private static final int FETCH_PAGE_SIZE = 200;
    private static final int MAX_FETCH_PAGES = 25;

    private final FarmFieldPageLister fieldLister;
    private final CycleReader cycleReader;
    private final VisitPageLister visitLister;
    private final OperationPageLister operationLister;
    private final SeasonPlanLookup seasonPlanLookup;

    /** Monta os dados do relatório em volta da fazenda e do produtor, que quem chama já leu e conferiu. */
    public ReportData load(GenerateReportDomainRequest request, String userId, Farm farm, Producer producer) {
        List<Field> fields = ownedRequestedFields(request, userId);

        // A partir daqui o filtro é SEMPRE esta lista, nunca a do request.
        // listByCycle/listByField não recebem userId, então filtrar pelos ids
        // pedidos deixaria um talhão alheio passar: bastaria informar a própria
        // fazenda (que passa na checagem de dono) e o talhão e o ciclo de outro
        // usuário para imprimir as visitas dele no PDF.
        Set<Long> ownedFieldIds = fields.stream().map(Field::getId).collect(Collectors.toSet());

        CycleSeasonResult season = loadOwnedSeason(request.getCycleId(), userId, ownedFieldIds);
        Cycle cycle = season == null ? null : season.cycle();

        List<Visit> visits = loadVisits(request, userId, ownedFieldIds).stream()
                .filter(visit -> ownedFieldIds.contains(visit.getFieldId()))
                .filter(visit -> withinPeriod(visit.getDate(), request))
                .sorted(Comparator.comparing(Visit::getDate, Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();

        List<Operation> operations = loadOperations(request, userId, ownedFieldIds).stream()
                .filter(operation -> ownedFieldIds.contains(operation.getFieldId()))
                .filter(operation -> withinPeriod(operation.getDate(), request))
                .sorted(Comparator.comparing(Operation::getDate, Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();

        LocalDate launchedPlanting = launchedPlantingDate(operations);
        return new ReportData(farm, producer, cycle, fields, visits, operations,
                season == null ? null : season.result(), loadZarcPlan(cycle, userId, launchedPlanting),
                launchedPlanting);
    }

    /** O plantio lançado é o mais antigo dos finalizados: a data em que a safra de fato começou no campo. */
    private static LocalDate launchedPlantingDate(List<Operation> operations) {
        return operations.stream()
                .filter(operation -> operation.getType() == OperationType.PLANTING
                        && operation.getStatus() == OperationStatus.COMPLETED && operation.getDate() != null)
                .map(Operation::getDate)
                .min(Comparator.naturalOrder())
                .orElse(null);
    }

    /**
     * O plano do ZARC da safra, lido pela fachada do ZARC (que confere o dono). O relatório não cai porque o ZARC
     * falhou: sem o plano, a seção diz que não há plano, e a falha vai para o log.
     */
    private ZarcSeasonPlan loadZarcPlan(Cycle cycle, String userId, LocalDate launchedPlanting) {
        if (cycle == null) {
            return null;
        }
        try {
            return seasonPlanLookup.findSeasonPlan(cycle.getId(), userId, launchedPlanting).orElse(null);
        } catch (RuntimeException e) {
            log.warn("context=ReportFieldWorkLoader, action=loadZarcPlan, result=failed, cycleId={}", cycle.getId(), e);
            return null;
        }
    }

    /**
     * Os talhões pedidos que são da fazenda do usuário. Uma consulta para os talhões da fazenda em vez de
     * uma por id: o findFieldById dentro do stream era N+1 e disparava 30 idas ao banco para 30 talhões,
     * antes de desenhar a primeira linha do PDF.
     */
    List<Field> ownedRequestedFields(GenerateReportDomainRequest request, String userId) {
        List<Long> requestedFieldIds = request.getFieldIds();
        return fetchAllPages(
                pageable -> fieldLister.listFields(request.getFarmId(), userId, pageable), "talhões")
                .stream()
                .filter(field -> requestedFieldIds.contains(field.getId()))
                .toList();
    }

    /**
     * Carrega o ciclo só depois de confirmar que ele pertence a um talhão do
     * usuário. Falha fechada: um ciclo alheio é recusado em vez de ser ignorado
     * em silêncio, porque só um request forjado informa ciclo de outro dono — e
     * mesmo o nome e a cultura dele já seriam vazamento.
     */
    Cycle loadOwnedCycle(Long cycleId, String userId, Set<Long> ownedFieldIds) {
        if (cycleId == null) {
            return null;
        }
        return requireInOwnedFields(cycleReader.findById(cycleId, userId), ownedFieldIds);
    }

    /**
     * A mesma conferência, trazendo o resultado da safra (custo e colheita) calculado pelo módulo de safras,
     * que é a fonte única da conta. Só o relatório usa; a checagem do pedido fica no {@link #loadOwnedCycle}.
     */
    private CycleSeasonResult loadOwnedSeason(Long cycleId, String userId, Set<Long> ownedFieldIds) {
        if (cycleId == null) {
            return null;
        }
        CycleSeasonResult season = cycleReader.findResult(cycleId, userId);
        requireInOwnedFields(season == null ? null : season.cycle(), ownedFieldIds);
        return season;
    }

    private static Cycle requireInOwnedFields(Cycle cycle, Set<Long> ownedFieldIds) {
        if (cycle == null || !ownedFieldIds.contains(cycle.getFieldId())) {
            throw new IllegalArgumentException("Ciclo informado não pertence aos talhões selecionados.");
        }
        return cycle;
    }

    /**
     * Com safra informada, busca pelo ciclo — já validado como pertencente aos
     * talhões do usuário. Sem safra, busca pelos talhões CONFIRMADOS como dele,
     * não pelos ids que vieram no request.
     */
    private List<Visit> loadVisits(GenerateReportDomainRequest request, String userId, Set<Long> ownedFieldIds) {
        if (request.getCycleId() != null) {
            return fetchAllPages(pageable -> visitLister.listByCycle(request.getCycleId(), pageable, userId),
                    "visitas");
        }
        List<Visit> visits = new ArrayList<>();
        for (Long fieldId : ownedFieldIds) {
            visits.addAll(fetchAllPages(pageable -> visitLister.listByField(fieldId, pageable, userId), "visitas"));
        }
        return visits;
    }

    private List<Operation> loadOperations(GenerateReportDomainRequest request, String userId, Set<Long> ownedFieldIds) {
        if (request.getCycleId() != null) {
            return fetchAllPages(pageable -> operationLister.listByCycle(request.getCycleId(), pageable, userId), "operações");
        }
        List<Operation> operations = new ArrayList<>();
        for (Long fieldId : ownedFieldIds) {
            operations.addAll(fetchAllPages(
                    pageable -> operationLister.listOperationsByField(fieldId, userId, pageable), "operações"));
        }
        return operations;
    }

    /**
     * Percorre todas as páginas do repositório. O freio de MAX_FETCH_PAGES existe
     * contra laço infinito, não como teto de conteúdo — e quando ele corta, o
     * corte é logado: relatório truncado em silêncio é documento falso.
     */
    private <T> List<T> fetchAllPages(Function<Pageable, Page<T>> loader, String label) {
        List<T> all = new ArrayList<>();
        int pageNumber = 0;
        Page<T> page;

        do {
            page = loader.apply(PageRequest.of(pageNumber, FETCH_PAGE_SIZE));
            all.addAll(page.getContent());
            pageNumber++;
        } while (page.hasNext() && pageNumber < MAX_FETCH_PAGES);

        if (page.hasNext()) {
            log.warn("Relatório truncado em {} {}: freio de {} páginas atingido.", all.size(), label, MAX_FETCH_PAGES);
        }
        return all;
    }

    /**
     * Aplica o recorte de datas pedido na tela. Sem período informado, tudo entra;
     * com período, registro sem data fica de fora, porque não há como afirmar que
     * ele pertence à janela.
     */
    private boolean withinPeriod(LocalDate date, GenerateReportDomainRequest request) {
        LocalDate start = request.getPeriodStart();
        LocalDate end = request.getPeriodEnd();

        if (start == null && end == null) {
            return true;
        }
        if (date == null) {
            return false;
        }
        if (start != null && date.isBefore(start)) {
            return false;
        }
        return end == null || !date.isAfter(end);
    }
}
