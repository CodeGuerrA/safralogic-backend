package com.safralogic.backend.modules.reports.domain.port;

/** Cota de envios de e-mail por usuário: o SMTP e a reputação do remetente são de todos. */
public interface ReportEmailQuotaPort {

    /** Os limites, numa fonte só: o adaptador, a documentação da rota e os testes leem daqui. */
    int PER_MINUTE = 5;
    int PER_DAY = 50;

    /**
     * Gasta um envio da cota do usuário.
     *
     * @return 0 quando o envio está liberado; senão, os segundos a esperar para o próximo
     */
    long tryConsume(String userId);
}
