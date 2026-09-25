package com.safralogic.backend.modules.agrocalculator.domain.enums;

import java.util.List;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Método agronômico de cada cálculo, com a referência bibliográfica e as
 * premissas assumidas.
 *
 * Fica no domínio, e não em texto solto da camada web, porque a fonte faz
 * parte do resultado: uma dose de corretivo sem o manual que a sustenta não é
 * auditável pelo agrônomo que assina a recomendação.
 */
@Getter
@RequiredArgsConstructor
public enum AgronomicMethod {

    SOIL_FERTILITY_INDICES(
            "Índices do complexo sortivo (SB, CTC efetiva, CTC total, V%, m% e PST)",
            "SB = Ca + Mg + K + Na | t = SB + Al | T = SB + (H+Al) | V% = 100 x SB/T | m% = 100 x Al/t | PST = 100 x Na/T",
            "EMBRAPA SOLOS. Manual de Métodos de Análise de Solo. 3. ed. rev. ampl. Brasília, 2017. "
                    + "Parte II, cap. 6 - Complexo sortivo do solo. "
                    + "Classes de m%: EMBRAPA. Conceitos de fertilidade do solo e manejo adequado para as "
                    + "regiões tropicais. Boletim de Pesquisa e Desenvolvimento 8, 2010, Tabela 4 "
                    + "(adaptada de Osaki, 1991). "
                    + "PST e suas classes: EMBRAPA. Guia prático para interpretação de resultados "
                    + "de análises de solos. Aracaju: Embrapa Tabuleiros Costeiros, 2015. "
                    + "(Documentos, 206), Tabelas 2 e 4.",
            List.of(
                    "Teores trocáveis da camada arável informados pelo laudo, em cmolc/dm3 ou mmolc/dm3",
                    "Sódio é opcional e entra na soma de bases quando informado",
                    "Sem Al trocável no laudo (padrão IAC/SP, que determina H+Al em conjunto), "
                            + "a CTC efetiva e o m% não são calculados",
                    "PST sobre a CTC potencial (T); sem sódio no laudo, não é calculada",
                    "Classes de PST: NORMAL abaixo de 6%, ATTENTION de 6% a 15% e SODIC a "
                            + "partir de 15%. SODIC é alerta, não diagnóstico: a classificação de "
                            + "solo sódico exige também condutividade elétrica do extrato de "
                            + "saturação, RAS e pH (Tabela 2 do Doc. 206)")),

    LIMING_BASE_SATURATION(
            "Necessidade de calagem pelo método da saturação por bases",
            "NC (t/ha) = T x (V2 - V1) / 100 x f, onde f = 100 / PRNT",
            "SOUSA, D. M. G. de; LOBATO, E. Correção do solo e adubação da cultura da soja. "
                    + "Planaltina: EMBRAPA-CPAC, 1996. (Circular Técnica, 33). "
                    + "Mesmo método em EMBRAPA, Boletim de Pesquisa e Desenvolvimento 8, 2010.",
            List.of(
                    "Calcário incorporado na camada de 0-20 cm, em área total",
                    "V2 é definido pelo agrônomo conforme a cultura: 50% é o usual no Cerrado e "
                            + "70% no Sul/Sudeste",
                    "Dose zero quando a saturação atual já alcança a desejada")),

    GYPSUM_CLAY_CONTENT(
            "Necessidade de gesso agrícola em função do teor de argila",
            "DG (kg/ha) = 50 x argila(%) para culturas anuais | 75 x argila(%) para culturas perenes",
            "SOUSA, D. M. G. de; LOBATO, E.; REIN, T. A. Uso de gesso agrícola nos solos do Cerrado. "
                    + "Planaltina: Embrapa Cerrados, 2005. (Circular Técnica, 32).",
            List.of(
                    "Gesso agrícola com 15% de enxofre, aplicado a lanço",
                    "Indicação quando a camada subsuperficial apresenta m% acima de 20% "
                            + "ou cálcio abaixo de 0,5 cmolc/dm3",
                    "Amostragem de 20-40 e 40-60 cm para anuais, acrescida de 60-80 cm para perenes")),

    LIMING_SMP_INDEX(
            "Necessidade de calagem pelo índice SMP (método oficial do RS e de SC)",
            "Dose tabelada pelo índice SMP e pelo pH em água desejado (Tabela 6.2), corrigida por 100 / PRNT",
            "COMISSÃO DE QUÍMICA E FERTILIDADE DO SOLO - RS/SC. Manual de adubação e de calagem "
                    + "para os Estados do Rio Grande do Sul e de Santa Catarina. 10. ed. "
                    + "Porto Alegre: SBCS - Núcleo Regional Sul, 2004. Tabela 6.2.",
            List.of(
                    "Índice SMP determinado pela solução tampão a pH 7,5 (Shoemaker et al., 1961)",
                    "Dose tabelada para calcário com PRNT 100%, corrigida pelo PRNT informado",
                    "pH de referência conforme a cultura (Tabela 6.1 do manual): 6,0 para a maioria "
                            + "dos grãos; 5,5 em plantio direto consolidado",
                    "O manual desaconselha calagem quando a saturação por bases já supera 80%",
                    "Calibrado para os solos do RS e de SC")),

    CATION_BALANCE(
            "Balanço de cátions: relações entre bases e participação de Ca, Mg e K na CTC a pH 7,0",
            "Ca/Mg | Ca/K | Mg/K | (Ca+Mg)/K | %Ca = 100 x Ca/T | %Mg = 100 x Mg/T | %K = 100 x K/T, "
                    + "com T = SB + (H+Al)",
            "LOPES, A. S.; GUILHERME, L. R. G. Interpretação de análise de solo: conceitos e "
                    + "aplicações. Ed. rev. São Paulo: ANDA, 2004. (Boletim Técnico, 2). "
                    + "Participações: balanço teórico ideal de saturação de cátions da CTC a pH 7,0 "
                    + "(Ca 60-70%, Mg 10-20%, K 2-5%). Relações: Tabela 5A do anexo, coluna "
                    + "\"Adequado\" (adaptada de SOUSA & LOBATO, 2002): Ca/Mg 2-10, Ca/K 15-25, "
                    + "Mg/K 5-15, (Ca+Mg)/K 20-30.",
            List.of(
                    "Teores trocáveis da camada arável em cmolc/dm3 ou mmolc/dm3; as relações "
                            + "independem da unidade e as participações usam a CTC a pH 7,0 (T)",
                    "ADEQUATE é a faixa \"Adequado\" da fonte; abaixo dela ficam os níveis "
                            + "\"Baixo\" e \"Médio\" da Tabela 5A (BELOW_RANGE) e acima, o "
                            + "\"Alto\" (ABOVE_RANGE)",
                    "Relação com divisor zero (Mg ou K ausentes na amostra) vem nula, com o "
                            + "motivo, em vez de erro",
                    "A fonte ressalva que a relação Ca:Mg deve ficar entre 1:1 e 10:1, "
                            + "respeitando-se sempre o teor mínimo de 0,5 cmolc/dm3"));

    private final String methodName;
    private final String formula;
    private final String source;
    private final List<String> assumptions;
}
