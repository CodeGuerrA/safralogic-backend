package com.safralogic.backend.modules.ai.infrastructure.agent.worker.agronomy;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.function.Consumer;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.ai.infrastructure.agent.support.KnowledgeSearchTally;

import reactor.core.publisher.Flux;

/**
 * O caso real de 18/11/2026: a Embrapa fechou a conexão, o subagente devolveu o aviso fixo e mesmo assim o
 * orquestrador escreveu um diagnóstico de memória com o título "Embrapa". As ferramentas rodam entre os turnos do
 * modelo; o dublê faz a busca acontecer nesse intervalo, como no stream real.
 */
class SimpleAgroWorkerGroundingTest {

    private static final String BEFORE_TOOL = "Vou consultar a base da Embrapa.";
    private static final String AFTER_TOOL = "## Diagnóstico e Manejo (Embrapa RespondeAgro)\nFerrugem-asiática…";

    private static List<String> streamWithSearch(Consumer<KnowledgeSearchTally> search) {
        KnowledgeSearchTally tally = new KnowledgeSearchTally();
        Flux<String> model = Flux.concat(
                Flux.just(BEFORE_TOOL),
                Flux.defer(() -> {
                    search.accept(tally);
                    return Flux.<String>empty();
                }),
                Flux.just(AFTER_TOOL));
        return SimpleAgroWorker.withoutUngroundedText(model, tally).collectList().block();
    }

    @Test
    void embrapaFailedAndNothingRead_textAfterTheSearchIsCutAndTheFixedLineCloses() {
        assertThat(streamWithSearch(KnowledgeSearchTally::recordFailed))
                .containsExactly(BEFORE_TOOL, SimpleAgroWorker.EMBRAPA_UNAVAILABLE);
    }

    @Test
    void embrapaAnswered_everythingPasses() {
        assertThat(streamWithSearch(tally -> {
            tally.recordFailed();
            tally.recordFound();
        })).containsExactly(BEFORE_TOOL, AFTER_TOOL);
    }

    /** Ajuda, AGROFIT sozinho ou base sem resultado: nada é cortado aqui (o prompt cuida do "sem resultado"). */
    @Test
    void noEmbrapaFailure_everythingPasses() {
        assertThat(streamWithSearch(tally -> {
        })).containsExactly(BEFORE_TOOL, AFTER_TOOL);
    }
}
