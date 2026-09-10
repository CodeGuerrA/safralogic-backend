package com.safralogic.backend.modules.agrocalculator.domain.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.agrocalculator.domain.dto.SmpLimingDomainRequest;
import com.safralogic.backend.modules.agrocalculator.domain.enums.TargetPh;
import com.safralogic.backend.modules.agrocalculator.domain.model.SmpLiming;

/**
 * Método oficial do RS e de SC: a dose vem da Tabela 6.2 do Manual de Adubação
 * e de Calagem para os Estados do RS e de SC (SBCS/NRS), indexada pelo índice
 * SMP e pelo pH em água desejado. Os valores tabelados são para PRNT 100%.
 */
class SmpLimingCalculatorTest {

    private final SmpLimingCalculator calculator = new SmpLimingCalculator();

    private static SmpLimingDomainRequest request(String smp, TargetPh alvo, String prnt) {
        return new SmpLimingDomainRequest(new BigDecimal(smp), alvo, new BigDecimal(prnt), null);
    }

    @Test
    void calculate_smp57TargetPh60_usaOValorDaTabela() {
        // Tabela 6.2: SMP 5,7 · pH 6,0 -> 4,8 t/ha (PRNT 100%)
        SmpLiming r = calculator.calculate(request("5.7", TargetPh.PH_6_0, "100"));

        assertThat(r.dosePerHectareTons()).isEqualByComparingTo(new BigDecimal("4.8"));
    }

    @Test
    void calculate_smp57TargetPh55_usaAColunaCerta() {
        // mesma linha, coluna do pH 5,5 -> 2,8 t/ha
        assertThat(calculator.calculate(request("5.7", TargetPh.PH_5_5, "100")).dosePerHectareTons())
                .isEqualByComparingTo(new BigDecimal("2.8"));
    }

    @Test
    void calculate_prntAbaixoDe100_corrigeADose() {
        // 4,8 t/ha a PRNT 100 -> 4,8 x 100/75 = 6,4 t/ha
        assertThat(calculator.calculate(request("5.7", TargetPh.PH_6_0, "75")).dosePerHectareTons())
                .isEqualByComparingTo(new BigDecimal("6.40"));
    }

    @Test
    void calculate_smpMuitoAcido_usaOTetoDaTabela() {
        // SMP 4,4 é o primeiro valor tabelado: 21,0 t/ha para pH 6,0
        assertThat(calculator.calculate(request("4.4", TargetPh.PH_6_0, "100")).dosePerHectareTons())
                .isEqualByComparingTo(new BigDecimal("21.0"));
    }

    @Test
    void calculate_smpEntreLinhas_arredondaParaADecimaMaisProxima() {
        // 5,74 cai na linha 5,7
        assertThat(calculator.calculate(request("5.74", TargetPh.PH_6_0, "100")).dosePerHectareTons())
                .isEqualByComparingTo(new BigDecimal("4.8"));
    }

    @Test
    void calculate_smpAcimaDaTabela_doseZero() {
        // Acima de 6,9 o solo não precisa de correção pelo método
        assertThat(calculator.calculate(request("7.2", TargetPh.PH_6_0, "100")).dosePerHectareTons())
                .isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    void calculate_smpAbaixoDaTabela_lancaPorqueEstaForaDaFaixa() {
        assertThatThrownBy(() -> calculator.calculate(request("4.0", TargetPh.PH_6_0, "100")))
                .isInstanceOf(RuntimeException.class);
    }

    @Test
    void calculate_prntZero_lanca() {
        assertThatThrownBy(() -> calculator.calculate(request("5.7", TargetPh.PH_6_0, "0")))
                .isInstanceOf(RuntimeException.class);
    }

    @Test
    void calculate_comArea_multiplicaOTotal() {
        SmpLiming r = calculator.calculate(new SmpLimingDomainRequest(
                new BigDecimal("5.7"), TargetPh.PH_6_0, new BigDecimal("100"), new BigDecimal("30")));

        assertThat(r.totalTons()).isEqualByComparingTo(new BigDecimal("144.0"));
    }
}
