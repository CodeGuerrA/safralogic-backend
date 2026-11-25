package com.safralogic.backend.modules.ai.infrastructure.agent.worker.soilcalculation;

import java.util.List;
import java.util.Map;

import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;

/**
 * A fonte de cada método de calagem e de gessagem em linhas com rótulo, para o chat mostrar um dado por linha.
 * Os dados saem da citação de {@link AgronomicMethod#getSource()}, que segue como está para a calculadora, o
 * histórico e o PDF. Método sem linhas aqui cai na citação inteira.
 */
final class MethodSourceLines {

    /** Um dado da fonte: o rótulo e o valor. */
    record Line(String label, String value) {
    }

    private static final Map<AgronomicMethod, List<Line>> LINES = Map.of(
            AgronomicMethod.LIMING_BASE_SATURATION, List.of(
                    new Line("Circular técnica", "Correção do solo e adubação da cultura da soja (Circular Técnica, 33)"),
                    new Line("Autores", "D. M. G. de Sousa e E. Lobato"),
                    new Line("Publicação", "EMBRAPA-CPAC, Planaltina, 1996"),
                    new Line("Mesmo método em", "EMBRAPA, Boletim de Pesquisa e Desenvolvimento 8, 2010"),
                    new Line("Ajuste de profundidade e área",
                            "QC = NC x SC/100 x PF/20, com NC para 0-20 cm: A. L. Borges, E. A. Girardi e L. da S. "
                                    + "Souza, Calagem e adubação para os citros, em Recomendações de calagem e adubação "
                                    + "para abacaxi, acerola, banana, citros, mamão, mandioca, manga e maracujá "
                                    + "(A. L. Borges, ed.), Embrapa, Brasília, DF, 2021, cap. 9, p. 170; mesma regra "
                                    + "da 5ª Aproximação (CFSEMG, 1999, cap. 8)")),
            AgronomicMethod.LIMING_SMP_INDEX, List.of(
                    new Line("Manual", "Manual de calagem e adubação para os Estados do Rio Grande do Sul e de "
                            + "Santa Catarina, 11. ed."),
                    new Line("Autoria", "Comissão de Química e Fertilidade do Solo - RS/SC"),
                    new Line("Publicação", "SBCS - Núcleo Regional Sul, Porto Alegre, 2016"),
                    new Line("Onde está", "Tabela 5.2 (mesmos valores da Tabela 6.2 da 10. ed., 2004)"),
                    new Line("Proporção da profundidade", "cap. 3 (0-30 cm = 1,5 x a dose de 0-20 cm)")),
            AgronomicMethod.LIMING_ALUMINUM_CALCIUM_MAGNESIUM, List.of(
                    new Line("Manual", "Recomendações para o uso de corretivos e fertilizantes em Minas Gerais: "
                            + "5ª Aproximação"),
                    new Line("Editores", "A. C. Ribeiro, P. T. G. Guimarães e V. H. Alvarez V."),
                    new Line("Publicação", "CFSEMG, Viçosa (MG), 1999"),
                    new Line("Capítulo", "8, Calagem, de V. H. Alvarez V. e A. C. Ribeiro"),
                    new Line("Onde está", "item 8.2.1 (fórmula, observações sobre CA e CD negativos e quadros de Y) "
                            + "e Quadro 8.1 (mt e X por cultura)")),
            AgronomicMethod.GYPSUM_CLAY_CONTENT, List.of(
                    new Line("Circular técnica", "Uso de gesso agrícola nos solos do Cerrado (Circular Técnica, 32)"),
                    new Line("Autores", "D. M. G. de Sousa, E. Lobato e T. A. Rein"),
                    new Line("Publicação", "Embrapa Cerrados, Planaltina, 2005")),
            AgronomicMethod.GYPSUM_BOLETIM_100, List.of(
                    new Line("Manual", "Recomendações de adubação e calagem para o Estado de São Paulo, "
                            + "2. ed. rev. atual. (Boletim Técnico, 100)"),
                    new Line("Editores", "B. van Raij, H. Cantarella, J. A. Quaggio e A. M. C. Furlani"),
                    new Line("Publicação", "Instituto Agronômico/Fundação IAC, Campinas, 1996"),
                    new Line("Onde está", "item 6.4 (redução da acidez do subsolo) e recomendações de café, "
                            + "cana-de-açúcar e forrageiras")));

    private MethodSourceLines() {
    }

    /** As linhas do método, ou lista vazia quando ele ainda não tem. */
    static List<Line> of(AgronomicMethod method) {
        return LINES.getOrDefault(method, List.of());
    }
}
