package com.safralogic.backend.modules.zarc.domain.model;

import java.time.LocalDate;

/**
 * Decêndios da Tábua de Risco: dec1 a dec36, três por mês.
 *
 * CONVENÇÃO, não fato da fonte: o dicionário de dados do MAPA só diz "período de plantio no ano separado por
 * decêndios de 1 a 36", sem dizer a que datas cada um corresponde. Aqui se adota dec1 = 1 a 10 de janeiro, dec2 =
 * 11 a 20, dec3 = 21 ao fim do mês, e assim por diante (o dia 31 entra no terceiro). A tela depende desta convenção.
 */
public final class Decendio {

    public static final int COUNT = 36;

    private static final int PER_MONTH = 3;
    private static final int FIRST_DECENDIO_LAST_DAY = 10;
    private static final int SECOND_DECENDIO_LAST_DAY = 20;

    private Decendio() {
    }

    /** O decêndio (1 a 36) a que a data pertence, pela convenção acima. */
    public static int of(LocalDate date) {
        int day = date.getDayOfMonth();
        int withinMonth = day <= FIRST_DECENDIO_LAST_DAY ? 1 : day <= SECOND_DECENDIO_LAST_DAY ? 2 : 3;
        return (date.getMonthValue() - 1) * PER_MONTH + withinMonth;
    }
}
