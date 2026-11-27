package com.safralogic.backend.modules.visit.domain.entity;

import static com.safralogic.backend.shared.util.BrazilDateTime.nowDate;
import static com.safralogic.backend.shared.util.BrazilDateTime.nowDateTime;
import static com.safralogic.backend.shared.util.BrazilDateTime.nowTime;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import com.safralogic.backend.modules.visit.domain.enums.VisitStatus;
import com.safralogic.backend.shared.util.BrazilDateTime;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
public class Visit {

    private Long id;
    private Long fieldId;
    private Long cycleId;
    private String title;
    private LocalDate date;
    private LocalTime startTime;
    private LocalDate endDate;
    private LocalTime endTime;
    private String diagnosis;
    private String activities;
    private String nextSteps;

    /** Chaves de objeto das fotos, na ordem de exibição; o formato da coluna é assunto da persistência. */
    private List<String> photos;
    private String userId;

    /** Identificador de envio do cliente (idempotência da criação); null no cliente web. */
    private UUID clientRequestId;

    /** Início informado pelo relógio do aparelho (null no web); a hora de negócio é a de horaInicio. */
    private Instant occurredAtClient;

    /** Fim informado pelo relógio do aparelho (null no web). */
    private Instant finishedAtClient;

    /**
     * Itens diagnósticos da visita técnica: praga/doença + nível de severidade.
     */
    @Builder.Default
    private Set<VisitDiagnosticItem> diagnosticItems = new HashSet<>();

    @Builder.Default
    private VisitStatus status = VisitStatus.OPEN;

    @Builder.Default
    private boolean active = true;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime deactivatedAt;

    public void update(String title, String diagnosis, String activities, String nextSteps) {
        this.title = title;
        this.diagnosis = diagnosis;
        this.activities = activities;
        this.nextSteps = nextSteps;
    }

    /**
     * Marca a visita como alterada. Itens diagnósticos ficam numa coleção inversa (mappedBy): trocar só
     * eles não suja a linha da visita e o @PreUpdate não roda, então o feed de sincronização não os veria.
     */
    public void touch() {
        this.updatedAt = nowDateTime();
    }

    /** Nunca nulo: visita sem foto devolve lista vazia. */
    public List<String> getPhotos() {
        return photos == null ? List.of() : photos;
    }

    public void replacePhotos(List<String> photoKeys) {
        this.photos = List.copyOf(photoKeys);
    }

    public boolean isFromField(Long fieldId) {
        return this.fieldId != null && this.fieldId.equals(fieldId);
    }

    public void deactivate() {
        this.active = false;
        this.deactivatedAt = nowDateTime();
    }

    public void finish() {
        this.status = VisitStatus.FINALIZED;
        this.endDate = nowDate();
        this.endTime = nowTime();
    }

    /** A visita está finalizada exatamente com este fim: é como o assistente a deixou, e ninguém mexeu depois. */
    public boolean isFinishedAt(LocalDate date, LocalTime time) {
        return status == VisitStatus.FINALIZED && Objects.equals(endDate, date) && Objects.equals(endTime, time);
    }

    /**
     * Reabre uma visita finalizada: volta a OPEN e apaga o fim. É o Desfazer da finalização feita pelo assistente;
     * visita aberta não tem o que reabrir.
     */
    public void reopen() {
        if (this.status != VisitStatus.FINALIZED) {
            throw new IllegalStateException("Só uma visita finalizada pode ser reaberta");
        }
        this.status = VisitStatus.OPEN;
        this.endDate = null;
        this.endTime = null;
        this.finishedAtClient = null;
    }

    /**
     * Finaliza com a hora do campo (app offline, F8): o fim vale a hora em que a pessoa terminou, não a
     * do envio. O instante original fica em finishedAtClient.
     */
    public void finish(Instant finishedAt) {
        if (finishedAt == null) {
            finish();
            return;
        }
        this.status = VisitStatus.FINALIZED;
        this.finishedAtClient = finishedAt;
        this.endDate = finishedAt.atZone(BrazilDateTime.ZONE).toLocalDate();
        this.endTime = finishedAt.atZone(BrazilDateTime.ZONE).toLocalTime();
    }

    public void addDiagnosticItem(VisitDiagnosticItem item) {
        if (this.diagnosticItems == null) {
            this.diagnosticItems = new HashSet<>();
        }
        if (item != null) {
            this.diagnosticItems.add(item);
        }
    }

    public void setDiagnosticItems(Set<VisitDiagnosticItem> items) {
        this.diagnosticItems = items != null ? items : new HashSet<>();
    }
}
