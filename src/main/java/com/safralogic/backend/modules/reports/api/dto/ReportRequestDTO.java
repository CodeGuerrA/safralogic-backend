package com.safralogic.backend.modules.reports.api.dto;

import java.time.LocalDate;
import java.util.UUID;
import java.util.List;

import com.safralogic.backend.modules.reports.domain.dto.GenerateReportDomainRequest;
import com.safralogic.backend.modules.reports.domain.enums.ReportType;

import com.fasterxml.jackson.annotation.JsonIgnore;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReportRequestDTO {

    @NotNull(message = "O identificador da fazenda é obrigatório.")
    private Long farmId;

    @NotEmpty(message = "Informe ao menos um talhão.")
    @Size(max = 100, message = "Informe no máximo 100 talhões por relatório.")
    private List<@NotNull(message = "Talhão inválido.") Long> fieldIds;

    /**
     * Opcional de propósito: a tela só exige safra quando o talhão tem ciclos
     * cadastrados (reports.js, validate()). Talhão novo, antes da primeira safra,
     * envia nulo — e exigir aqui devolveria 400 num fluxo que sempre funcionou.
     * Sem ciclo, visitas e operações são buscadas por talhão.
     */
    private Long cycleId;

    @NotNull(message = "O tipo do relatório é obrigatório.")
    private ReportType type;

    /**
     * Recorte de datas escolhido na tela. Visitas e operações fora dele ficam de
     * fora do PDF — sem isso o documento traria o ciclo inteiro e divergiria do
     * que o usuário viu ao pedir, que é pior que um erro porque não dá sinal.
     * Limite aberto quando nulo.
     */
    private LocalDate periodStart;
    private LocalDate periodEnd;

    /** Texto livre que o usuário anexa ao final do relatório. O limite é o da coluna (2000). */
    @Size(max = 2000, message = "A observação pode ter no máximo 2000 caracteres.")
    private String observation;

    /**
     * Quando falso, o PDF é montado apenas com os dados do banco. Quando
     * verdadeiro, a síntese da IA entra por cima — e se ela falhar, o relatório
     * cai para a versão sem IA em vez de falhar por inteiro.
     */
    @Builder.Default
    private boolean useAi = false;

    /** Período invertido geraria um relatório vazio sem dar sinal: recusa na entrada. */
    @JsonIgnore
    @AssertTrue(message = "A data inicial não pode ser depois da data final.")
    public boolean isPeriodConsistent() {
        return periodStart == null || periodEnd == null || !periodStart.isAfter(periodEnd);
    }

    /**
     * Identificador de envio gerado pelo app (opcional). Reenviar o mesmo valor não gera outro
     * relatório: devolve o já arquivado, antes de montar o PDF e de chamar a IA. Vale por usuário; o
     * mesmo valor em outro talhão responde 409.
     */
    private UUID clientRequestId;

    /** O pedido como a aplicação o recebe, depois de validado aqui. */
    public GenerateReportDomainRequest toDomainRequest() {
        return GenerateReportDomainRequest.builder()
                .farmId(farmId)
                .fieldIds(fieldIds)
                .cycleId(cycleId)
                .type(type)
                .periodStart(periodStart)
                .periodEnd(periodEnd)
                .observation(observation)
                .useAi(useAi)
                .clientRequestId(clientRequestId)
                .build();
    }
}
