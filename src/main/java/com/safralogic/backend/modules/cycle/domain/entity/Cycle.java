package com.safralogic.backend.modules.cycle.domain.entity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

import com.safralogic.backend.modules.cycle.domain.enums.CycleErrorCode;
import com.safralogic.backend.modules.cycle.domain.enums.CycleStatus;
import com.safralogic.backend.modules.cycle.domain.exception.CycleHarvestException;

import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Cycle {

    private Long id;

    /**
     * Versão da linha para o bloqueio otimista: quem lê a safra guarda a versão, e a gravação só vale se ela ainda
     * for a do banco. Nulo na safra que ainda não foi gravada.
     */
    private Long version;

    private Long fieldId;
    private String name;
    private String culture;
    private LocalDate startDate;
    private LocalDate endDate;

    @Builder.Default
    private CycleStatus status = CycleStatus.ACTIVE;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    /** Quem iniciou a safra (sub do token); nulo nas safras antigas. Dono da chave de idempotência. */
    private String createdBy;

    /** Identificador de envio do app offline; nulo no web. */
    private UUID clientRequestId;

    /** Sacas de 60 kg do romaneio, já com o desconto de umidade do comprador; nulo antes da colheita. */
    private BigDecimal harvestedBags;

    /** Área colhida em ha, guardada na colheita: se o talhão mudar depois, o resultado da safra não muda. */
    private BigDecimal harvestedAreaHectares;

    /** Preço da saca em R$; opcional (sem ele, a safra mostra custo e produtividade, sem receita). */
    private BigDecimal salePricePerBag;

    /**
     * Preço esperado da saca em R$, digitado antes da colheita para dar o ponto de equilíbrio da safra em andamento.
     * Nulo quando não informado; o preço da colheita, quando existe, vale mais que ele.
     */
    private BigDecimal expectedSalePricePerBag;

    /** Regra única de encerramento: situação concluída e data de término. */
    public void complete(LocalDate endDate) {
        this.status = CycleStatus.COMPLETED;
        this.endDate = endDate;
    }

    /**
     * Lança ou corrige a colheita. A safra encerrada é só leitura (o CycleAccessGuard recusa antes): a colheita se
     * lança com a safra em andamento. Sem área, vale o talhão todo; área maior que o talhão é recusada, sem mudar
     * nada.
     */
    public void recordHarvest(BigDecimal bags, BigDecimal areaHectares, BigDecimal pricePerBag,
            BigDecimal fieldAreaHectares) {
        BigDecimal area = areaHectares != null ? areaHectares : fieldAreaHectares;
        if (area != null && fieldAreaHectares != null && area.compareTo(fieldAreaHectares) > 0) {
            throw new CycleHarvestException(CycleErrorCode.CYCLE_HARVEST_AREA_EXCEEDS_FIELD,
                    "Área colhida maior que a área do talhão: safra id=" + this.id);
        }
        this.harvestedBags = bags;
        this.harvestedAreaHectares = area;
        this.salePricePerBag = pricePerBag;
    }

    /**
     * Informa, corrige ou apaga (nulo) o preço esperado da saca. Só na safra em andamento: a encerrada é só leitura
     * (a API recusa antes, no CycleAccessGuard, com 422). O preço precisa ser maior que zero; recusado, nada muda.
     */
    public void changeExpectedSalePrice(BigDecimal price) {
        if (isCompleted()) {
            throw new CycleHarvestException(CycleErrorCode.CYCLE_READ_ONLY,
                    "Safra encerrada: só leitura. cycleId=" + this.id);
        }
        if (price != null && price.signum() <= 0) {
            throw new CycleHarvestException(CycleErrorCode.CYCLE_EXPECTED_PRICE_NOT_POSITIVE,
                    "O preço esperado da saca deve ser maior que zero: safra id=" + this.id);
        }
        this.expectedSalePricePerBag = price;
    }

    /** Safra encerrada: só leitura (a regra de recusa fica no CycleAccessGuard, que responde 422). */
    public boolean isCompleted() {
        return this.status == CycleStatus.COMPLETED;
    }

    public boolean isFromField(Long fieldId) {
        return this.fieldId != null && this.fieldId.equals(fieldId);
    }
}
