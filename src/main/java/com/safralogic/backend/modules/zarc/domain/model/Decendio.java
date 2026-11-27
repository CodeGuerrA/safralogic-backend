package com.safralogic.backend.modules.zarc.domain.model;

import java.time.LocalDate;
import java.time.Month;
import java.time.MonthDay;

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

    /** O primeiro dia do decêndio (1 a 36): 1, 11 ou 21 do mês dele. */
    public static MonthDay firstDay(int decendio) {
        int withinMonth = (decendio - 1) % PER_MONTH;
        return MonthDay.of(monthOf(decendio), withinMonth * 10 + 1);
    }

    /**
     * O último dia do decêndio: 10, 20 ou o fim do mês. Fevereiro conta 28 (o ano não está em jogo na tábua).
     */
    public static MonthDay lastDay(int decendio) {
        int withinMonth = (decendio - 1) % PER_MONTH;
        Month month = monthOf(decendio) == 0 ? Month.JANUARY : Month.of(monthOf(decendio));
        int day = withinMonth == 0 ? FIRST_DECENDIO_LAST_DAY : withinMonth == 1 ? SECOND_DECENDIO_LAST_DAY
                : month.length(false);
        return MonthDay.of(month, day);
    }

    private static int monthOf(int decendio) {
        return (decendio - 1) / PER_MONTH + 1;
    }
}
