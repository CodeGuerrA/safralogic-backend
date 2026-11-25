package com.safralogic.backend.modules.ai.application.port;

import com.safralogic.backend.modules.ai.application.worker.enums.FlowState;
import com.safralogic.backend.modules.ai.application.worker.enums.RouteDecision;

import reactor.core.publisher.Flux;

/**
 * Um especialista do assistente: responde às mensagens de uma rota. Quem fala com o modelo é o adaptador; a
 * aplicação só escolhe o especialista pela rota e marca o fluxo que ele abre.
 */
public interface Specialist {

    /** A rota que este especialista atende; uma por especialista. */
    RouteDecision route();

    /** O fluxo que fica ativo enquanto a conversa é com ele. */
    FlowState flow();

    /** A resposta em pedaços: texto do modelo e eventos do chat. */
    Flux<String> answer(String message, String userId);

    /**
     * Como {@link #answer(String, String)}, com texto extra no papel de sistema: o retrato da tarefa que está sendo
     * retomada. A mensagem continua sendo só a fala da pessoa. Quem não usa contexto adicional não precisa
     * sobrescrever: o padrão ignora o texto; os especialistas de coleta, que podem ser retomados, o usam.
     */
    default Flux<String> answer(String message, String userId, String systemContext) {
        return answer(message, userId);
    }

    /**
     * A conversa na memória onde este especialista guarda as trocas. Os especialistas de ferramentas dividem a do
     * usuário; quem tem memória própria diz qual é, para a recusa ser apagada no lugar certo.
     */
    default String conversationId(String userId) {
        return userId;
    }
}
