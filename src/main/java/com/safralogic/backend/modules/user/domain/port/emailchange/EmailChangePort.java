package com.safralogic.backend.modules.user.domain.port.emailchange;

import java.time.Duration;
import java.util.Optional;

import com.safralogic.backend.modules.user.domain.dto.EmailChangeProgress;
import com.safralogic.backend.modules.user.domain.dto.PendingEmailChange;

/**
 * Guarda a troca de e-mail pendente. Há uma por usuário: pedir de novo substitui a anterior e
 * invalida os links dela. Cada link só pode ser usado uma vez, e as operações que decidem o destino
 * da troca (confirmar e cancelar) são atômicas: quem retira a troca do armazenamento vence.
 */
public interface EmailChangePort {

    /** Grava a troca pendente do usuário, descartando a anterior, e a apaga sozinha ao fim do prazo. */
    void save(PendingEmailChange pending, Duration validity);

    Optional<PendingEmailChange> findByUser(String userId);

    /**
     * Gasta um link de confirmação (do endereço novo ou do atual, o hash diz qual) numa operação
     * atômica: marca aquele lado como confirmado e, se o outro já tinha confirmado, retira a troca
     * inteira e devolve COMPLETED. Dois cliques simultâneos nunca confirmam duas vezes, e um
     * cancelamento simultâneo nunca coexiste com uma conclusão.
     */
    EmailChangeProgress confirm(String tokenHash);

    /**
     * Gasta o link "não fui eu": retira a troca inteira (todos os links deixam de valer). Vazio se o
     * hash é desconhecido, vencido, já usado ou se a troca já foi concluída.
     */
    Optional<PendingEmailChange> cancel(String cancelHash);

    /** Cancela a troca pendente do usuário, se houver. */
    void discard(String userId);

    /**
     * Devolve a troca ao armazenamento depois de uma falha técnica ao concluí-la, com o prazo que
     * restava, para a pessoa poder tentar o mesmo link outra vez. Não sobrescreve um pedido mais novo.
     */
    void restore(PendingEmailChange pending, Duration remaining);
}
